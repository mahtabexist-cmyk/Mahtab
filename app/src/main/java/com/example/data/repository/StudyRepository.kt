package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.BackupManager
import com.example.data.local.BackupPayload
import com.example.data.local.ChapterEntity
import com.example.data.local.DailyStudyLogEntity
import com.example.data.local.ExamResultEntity
import com.example.data.local.ExamSettingsEntity
import com.example.data.local.ExtraMissionEntity
import com.example.data.local.MentorMessageEntity
import com.example.data.local.MissionChapterCrossRef
import com.example.data.local.MissionEntity
import com.example.data.local.MissionWithChapters
import com.example.data.local.PlaylistEpisodeEntity
import com.example.data.local.PreloadedSyllabus
import com.example.data.local.RevisionScheduleMode
import com.example.data.local.RevisionTaskEntity
import com.example.data.local.RoutineDayStateEntity
import com.example.data.local.StudyVideoEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.SubjectWithChapters
import com.example.data.local.WeakTopicEntity
import com.example.domain.DateUtils
import com.example.domain.Master154Routine
import com.example.domain.YouTubeUrlParser
import com.example.watch.YouTubePlaylistFetcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed class OperationResult<out T> {
    data class Success<T>(val data: T) : OperationResult<T>()
    data class Error(val message: String) : OperationResult<Nothing>()
}

data class RoutineDayToggleOutcome(
    val dayNumber: Int,
    val isNowCompleted: Boolean,
    val revisionScheduledForTitle: String? = null
)

data class RevisionCompletionOutcome(
    val chapterTitle: String,
    val completedCycle: Int,
    val nextCycleNumber: Int? = null,
    val nextDueEpochDay: Long? = null
)

class StudyRepository(private val db: AppDatabase) {
    private val subjectDao = db.subjectDao()
    private val chapterDao = db.chapterDao()
    private val missionDao = db.missionDao()
    private val settingsDao = db.settingsDao()
    private val routineDayDao = db.routineDayDao()
    private val extraMissionDao = db.extraMissionDao()
    private val revisionTaskDao = db.revisionTaskDao()
    private val examResultDao = db.examResultDao()
    private val weakTopicDao = db.weakTopicDao()
    private val mentorMessageDao = db.mentorMessageDao()
    private val studyVideoDao = db.studyVideoDao()
    private val playlistEpisodeDao = db.playlistEpisodeDao()
    private val dailyStudyLogDao = db.dailyStudyLogDao()
    private val seedMutex = Mutex()

    val subjectsWithChapters: Flow<List<SubjectWithChapters>> =
        subjectDao.observeSubjectsWithChapters().map { list ->
            list.map { swc ->
                swc.copy(
                    chapters = swc.chapters.sortedWith(
                        compareBy<ChapterEntity> { it.paperNumber }
                            .thenBy { it.sortOrder }
                            .thenBy { it.id }
                    )
                )
            }
        }

    val missionsWithChapters: Flow<List<MissionWithChapters>> =
        missionDao.observeMissionsWithChapters().map { list ->
            list.map { mwc ->
                mwc.copy(
                    chapters = mwc.chapters.sortedWith(
                        compareBy<ChapterEntity> { it.subjectId }
                            .thenBy { it.paperNumber }
                            .thenBy { it.sortOrder }
                            .thenBy { it.id }
                    )
                )
            }
        }

    val examSettings: Flow<ExamSettingsEntity> =
        settingsDao.observeSettings().map { it ?: ExamSettingsEntity() }

    val routineDaysMap: Flow<Map<Int, RoutineDayStateEntity>> =
        routineDayDao.observeAllRoutineDays().map { list ->
            list.associateBy { it.dayIndex }
        }

    val extraMissions: Flow<List<ExtraMissionEntity>> =
        extraMissionDao.observeAllExtraMissions()

    val revisionTasks: Flow<List<RevisionTaskEntity>> =
        revisionTaskDao.observeAllRevisionTasks()

    val examResults: Flow<List<ExamResultEntity>> =
        examResultDao.observeAllExamResults()

    val weakTopics: Flow<List<WeakTopicEntity>> =
        weakTopicDao.observeAllWeakTopics()

    val mentorMessages: Flow<List<MentorMessageEntity>> =
        mentorMessageDao.observeMessages()

    val studyVideos: Flow<List<StudyVideoEntity>> =
        studyVideoDao.observeAllStudyVideos()

    val playlistEpisodes: Flow<List<PlaylistEpisodeEntity>> =
        playlistEpisodeDao.observeAllPlaylistEpisodes()

    val dailyStudyLogs: Flow<List<DailyStudyLogEntity>> =
        dailyStudyLogDao.observeAllLogs()

    suspend fun addStudyVideo(
        title: String,
        rawUrl: String,
        subjectLabel: String,
        preferInAppEmbed: Boolean? = null
    ): OperationResult<Long> {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) {
            return OperationResult.Error("Please enter a class or playlist title.")
        }
        val parsed = YouTubeUrlParser.parse(rawUrl)
            ?: return OperationResult.Error("Enter a valid YouTube video or playlist link.")
        val cleanSubject = subjectLabel.trim().ifEmpty { "Physics" }
        val id = studyVideoDao.insertStudyVideo(
            StudyVideoEntity(
                title = trimmedTitle,
                originalUrl = parsed.normalizedUrl,
                videoId = parsed.videoId,
                playlistId = parsed.playlistId,
                subjectLabel = cleanSubject,
                isPlaylist = parsed.isPlaylist,
                preferInAppEmbed = preferInAppEmbed,
                lastWatchedVideoId = parsed.videoId
            )
        )
        return OperationResult.Success(id)
    }

    suspend fun refreshPlaylistEpisodes(courseId: Long): OperationResult<Int> {
        val course = studyVideoDao.getAllStudyVideos().firstOrNull { it.id == courseId }
            ?: return OperationResult.Error("Course not found.")
        val playlistId = course.playlistId?.takeIf { it.isNotBlank() }
        val existingByVideoId = playlistEpisodeDao.getEpisodesForCourse(courseId).associateBy { it.videoId }

        val fetched = if (playlistId != null) {
            YouTubePlaylistFetcher.fetchPlaylistEpisodes(
                playlistId = playlistId,
                fallbackFirstVideoId = course.videoId
            )
        } else if (!course.videoId.isNullOrBlank()) {
            listOf(
                com.example.watch.FetchedPlaylistEpisode(
                    videoId = course.videoId,
                    episodeIndex = 1,
                    title = course.title,
                    durationText = ""
                )
            )
        } else {
            emptyList()
        }

        if (fetched.isEmpty()) {
            return if (existingByVideoId.isNotEmpty()) {
                OperationResult.Success(existingByVideoId.size)
            } else {
                OperationResult.Error("Could not load playlist lectures. Check internet or try Browser Sheet.")
            }
        }

        val entities = fetched.map { ep ->
            val old = existingByVideoId[ep.videoId]
            PlaylistEpisodeEntity(
                studyVideoId = courseId,
                videoId = ep.videoId,
                episodeIndex = ep.episodeIndex,
                title = ep.title,
                durationText = ep.durationText,
                isWatched = old?.isWatched ?: false
            )
        }

        db.withTransaction {
            playlistEpisodeDao.deleteEpisodesForCourse(courseId)
            playlistEpisodeDao.insertEpisodes(entities)
            if (course.lastWatchedVideoId.isNullOrBlank() && entities.isNotEmpty()) {
                studyVideoDao.setLastWatchedVideoId(courseId, entities.first().videoId)
            }
        }
        return OperationResult.Success(entities.size)
    }

    suspend fun togglePlaylistEpisodeWatched(episodeId: Long, watched: Boolean) {
        playlistEpisodeDao.setEpisodeWatched(episodeId, watched)
    }

    suspend fun markPlaylistEpisodePlayed(courseId: Long, videoId: String) {
        if (videoId.isNotBlank()) {
            studyVideoDao.setLastWatchedVideoId(courseId, videoId)
        }
    }

    suspend fun toggleStudyVideoWatched(id: Long, watched: Boolean) {
        studyVideoDao.setWatched(id, watched)
    }

    suspend fun setStudyVideoPreferredMode(id: Long, preferInAppEmbed: Boolean?) {
        studyVideoDao.setPreferredMode(id, preferInAppEmbed)
    }

    suspend fun deleteStudyVideo(id: Long) {
        studyVideoDao.deleteById(id)
    }

    suspend fun addMentorMessage(
        isFromUser: Boolean,
        text: String,
        hasImage: Boolean = false,
        isError: Boolean = false
    ): Long {
        return mentorMessageDao.insertMessage(
            MentorMessageEntity(
                isFromUser = isFromUser,
                text = text,
                hasImage = hasImage,
                isError = isError
            )
        )
    }

    suspend fun getAllMentorMessages(): List<MentorMessageEntity> =
        mentorMessageDao.getAllMessages()

    suspend fun clearMentorMessages() {
        mentorMessageDao.clearAllMessages()
    }

    suspend fun ensureInitialized(todayEpochDay: Long = DateUtils.todayEpochDay()) {
        seedMutex.withLock {
            val currentSettings = settingsDao.getSettings()
            val subjectCount = subjectDao.getSubjectCount()
            if (currentSettings == null || (!currentSettings.hasInitializedDefaults && subjectCount == 0)) {
                seedDefaultSyllabusInternal(preserveDeadline = currentSettings?.examDateEpochDay)
            }
            syncSelectedDayToCalendarInternal(todayEpochDay)
        }
    }

    private suspend fun syncSelectedDayToCalendarInternal(todayEpochDay: Long) {
        val current = settingsDao.getSettings() ?: return
        if (current.lastOpenedEpochDay == todayEpochDay) return
        val calendarOffset = (todayEpochDay - current.routineStartEpochDay).toInt()
        val planIndex = calendarOffset - current.shiftDays.coerceAtLeast(0)
        val clamped = if (calendarOffset >= 0) {
            planIndex.coerceIn(0, Master154Routine.ALL_DAYS.lastIndex)
        } else {
            0
        }
        settingsDao.upsertSettings(
            current.copy(
                selectedRoutineDayIndex = clamped,
                lastOpenedEpochDay = todayEpochDay
            )
        )
    }

    suspend fun resetToDefaultSyllabus(preserveDeadline: Boolean = true) {
        seedMutex.withLock {
            val currentDeadline = if (preserveDeadline) settingsDao.getSettings()?.examDateEpochDay else null
            seedDefaultSyllabusInternal(preserveDeadline = currentDeadline)
        }
    }

    private suspend fun seedDefaultSyllabusInternal(preserveDeadline: Long?) {
        db.withTransaction {
            missionDao.deleteAllMissions()
            subjectDao.deleteAllSubjects()

            PreloadedSyllabus.subjects.forEach { spec ->
                val subjectId = subjectDao.insertSubject(
                    SubjectEntity(
                        name = spec.name,
                        colorKey = spec.colorKey,
                        sortOrder = spec.sortOrder
                    )
                )
                val chapters = buildList {
                    spec.paper1Chapters.forEachIndexed { idx, title ->
                        add(
                            ChapterEntity(
                                subjectId = subjectId,
                                paperNumber = 1,
                                title = title,
                                sortOrder = idx + 1
                            )
                        )
                    }
                    spec.paper2Chapters.forEachIndexed { idx, title ->
                        add(
                            ChapterEntity(
                                subjectId = subjectId,
                                paperNumber = 2,
                                title = title,
                                sortOrder = idx + 1
                            )
                        )
                    }
                }
                chapterDao.insertChapters(chapters)
            }

            val existing = settingsDao.getSettings()
            settingsDao.upsertSettings(
                (existing ?: ExamSettingsEntity()).copy(
                    id = 1,
                    examTitle = existing?.examTitle ?: "HSC Science Exam",
                    examDateEpochDay = preserveDeadline,
                    hasInitializedDefaults = true
                )
            )
        }
    }

    suspend fun addSubject(name: String, colorKey: String): OperationResult<Long> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return OperationResult.Error("Subject name cannot be empty.")
        if (subjectDao.findByNameIgnoreCase(trimmed) != null) {
            return OperationResult.Error("Subject \"$trimmed\" already exists.")
        }
        val nextOrder = subjectDao.getMaxSortOrder() + 1
        val id = subjectDao.insertSubject(
            SubjectEntity(name = trimmed, colorKey = colorKey, sortOrder = nextOrder)
        )
        return OperationResult.Success(id)
    }

    suspend fun updateSubject(subject: SubjectEntity, newName: String, newColorKey: String): OperationResult<Unit> {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return OperationResult.Error("Subject name cannot be empty.")
        val existing = subjectDao.findByNameIgnoreCase(trimmed)
        if (existing != null && existing.id != subject.id) {
            return OperationResult.Error("Another subject named \"$trimmed\" already exists.")
        }
        subjectDao.updateSubject(subject.copy(name = trimmed, colorKey = newColorKey))
        return OperationResult.Success(Unit)
    }

    suspend fun deleteSubject(subject: SubjectEntity) {
        subjectDao.deleteSubject(subject)
    }

    suspend fun addChapter(subjectId: Long, paperNumber: Int, title: String): OperationResult<Long> {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return OperationResult.Error("Chapter name cannot be empty.")
        val normalizedPaper = paperNumber.coerceIn(1, 2)
        if (chapterDao.findDuplicateChapter(subjectId, normalizedPaper, trimmed) != null) {
            return OperationResult.Error("Chapter \"$trimmed\" already exists in this paper.")
        }
        val nextOrder = chapterDao.getMaxSortOrder(subjectId, normalizedPaper) + 1
        val id = chapterDao.insertChapter(
            ChapterEntity(
                subjectId = subjectId,
                paperNumber = normalizedPaper,
                title = trimmed,
                sortOrder = nextOrder
            )
        )
        return OperationResult.Success(id)
    }

    suspend fun updateChapter(
        chapter: ChapterEntity,
        newTitle: String,
        newPaperNumber: Int
    ): OperationResult<Unit> {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return OperationResult.Error("Chapter name cannot be empty.")
        val normalizedPaper = newPaperNumber.coerceIn(1, 2)
        val duplicate = chapterDao.findDuplicateChapter(chapter.subjectId, normalizedPaper, trimmed)
        if (duplicate != null && duplicate.id != chapter.id) {
            return OperationResult.Error("Chapter \"$trimmed\" already exists in this paper.")
        }
        chapterDao.updateChapter(
            chapter.copy(title = trimmed, paperNumber = normalizedPaper)
        )
        return OperationResult.Success(Unit)
    }

    suspend fun deleteChapter(chapter: ChapterEntity) {
        chapterDao.deleteChapter(chapter)
    }

    suspend fun setChapterCompletion(
        chapterId: Long,
        completed: Boolean,
        todayEpochDay: Long = DateUtils.todayEpochDay(),
        scheduleMode: RevisionScheduleMode = RevisionScheduleMode.AUTO_WEEKLY_7D
    ) {
        db.withTransaction {
            val chapter = chapterDao.getChapterById(chapterId) ?: return@withTransaction
            val wasCompleted = chapter.isCompleted
            chapterDao.setChapterCompletion(
                chapterId = chapterId,
                completed = completed,
                completedEpochDay = if (completed) todayEpochDay else null,
                completedTimestamp = if (completed) System.currentTimeMillis() else null
            )

            if (!wasCompleted && completed) {
                adjustDailyLogCounts(epochDay = todayEpochDay, chaptersDelta = 1)
            } else if (wasCompleted && !completed) {
                val targetDay = chapter.completedAtEpochDay ?: todayEpochDay
                adjustDailyLogCounts(epochDay = targetDay, chaptersDelta = -1)
            }

            // Sync matching routine block days & spaced/weekly revisions
            val subjectsById = subjectDao.getAllSubjects().associateBy { it.id }
            val subjectName = subjectsById[chapter.subjectId]?.name ?: return@withTransaction
            val matchingBlock = Master154Routine.MASTER_CHAPTERS.firstOrNull { block ->
                Master154Routine.matchesSyllabusChapter(
                    block = block,
                    subjectName = subjectName,
                    paperNumber = chapter.paperNumber,
                    chapterTitle = chapter.title
                )
            }

            if (matchingBlock != null) {
                val blockDays = Master154Routine.DAYS_BY_CHAPTER_ID[matchingBlock.id].orEmpty()
                val existingDays = routineDayDao.getAllRoutineDays().associateBy { it.dayIndex }
                val updatedDays = blockDays.map { d ->
                    val cur = existingDays[d.dayIndex] ?: RoutineDayStateEntity(dayIndex = d.dayIndex)
                    cur.copy(
                        isCompleted = completed,
                        check0 = completed,
                        check1 = completed,
                        check2 = completed,
                        check3 = completed,
                        check4 = completed,
                        completedEpochDay = if (completed) todayEpochDay else null
                    )
                }
                if (updatedDays.isNotEmpty()) {
                    routineDayDao.upsertRoutineDays(updatedDays)
                }
                if (completed && blockDays.isNotEmpty()) {
                    maybeScheduleRevisionInternal(
                        chapterKey = matchingBlock.id,
                        chapterTitle = matchingBlock.title,
                        subjectLabel = matchingBlock.subject,
                        sourceDayIndex = blockDays.last().dayIndex,
                        baseEpochDay = todayEpochDay,
                        isManual = false,
                        scheduleMode = scheduleMode,
                        sourceType = "ROUTINE"
                    )
                }
            } else if (completed) {
                // Chapter is only in Syllabus (e.g., Bangla/English/ICT or custom subject): still auto-schedule!
                maybeScheduleRevisionInternal(
                    chapterKey = "syllabus_${chapter.id}",
                    chapterTitle = chapter.title,
                    subjectLabel = subjectName,
                    sourceDayIndex = 0,
                    baseEpochDay = todayEpochDay,
                    isManual = false,
                    scheduleMode = scheduleMode,
                    sourceType = "SYLLABUS"
                )
            }
        }
    }

    suspend fun selectRoutineDay(dayIndex: Int) {
        val clamped = dayIndex.coerceIn(0, Master154Routine.ALL_DAYS.lastIndex)
        val current = settingsDao.getSettings() ?: ExamSettingsEntity(hasInitializedDefaults = true)
        settingsDao.upsertSettings(current.copy(selectedRoutineDayIndex = clamped))
    }

    suspend fun toggleRoutineDayComplete(
        dayIndex: Int,
        todayEpochDay: Long = DateUtils.todayEpochDay(),
        scheduleMode: RevisionScheduleMode = RevisionScheduleMode.AUTO_WEEKLY_7D
    ): RoutineDayToggleOutcome {
        val clamped = dayIndex.coerceIn(0, Master154Routine.ALL_DAYS.lastIndex)
        return db.withTransaction {
            val current = routineDayDao.getRoutineDay(clamped) ?: RoutineDayStateEntity(dayIndex = clamped)
            val newCompleted = !current.isCompleted
            val updated = current.copy(
                isCompleted = newCompleted,
                check0 = newCompleted,
                check1 = newCompleted,
                check2 = newCompleted,
                check3 = newCompleted,
                check4 = newCompleted,
                completedEpochDay = if (newCompleted) todayEpochDay else null
            )
            routineDayDao.upsertRoutineDay(updated)

            if (newCompleted && !current.isCompleted) {
                adjustDailyLogCounts(epochDay = todayEpochDay, routineDaysDelta = 1)
            } else if (!newCompleted && current.isCompleted) {
                adjustDailyLogCounts(epochDay = current.completedEpochDay ?: todayEpochDay, routineDaysDelta = -1)
            }

            if (newCompleted) {
                val allMap = routineDayDao.getAllRoutineDays().associateBy { it.dayIndex }
                val settings = settingsDao.getSettings() ?: ExamSettingsEntity(hasInitializedDefaults = true)
                if (settings.selectedRoutineDayIndex == clamped) {
                    val nextUndone = Master154Routine.ALL_DAYS.firstOrNull { d ->
                        d.dayIndex > clamped && !(allMap[d.dayIndex]?.isCompleted ?: false)
                    }?.dayIndex
                    if (nextUndone != null) {
                        settingsDao.upsertSettings(settings.copy(selectedRoutineDayIndex = nextUndone))
                    }
                }
            }

            val scheduledTitle = syncRoutineBlockToSyllabusAndRevision(clamped, todayEpochDay, scheduleMode)
            RoutineDayToggleOutcome(
                dayNumber = clamped + 1,
                isNowCompleted = newCompleted,
                revisionScheduledForTitle = scheduledTitle
            )
        }
    }

    suspend fun toggleRoutineChecklistItem(
        dayIndex: Int,
        itemIndex: Int,
        todayEpochDay: Long = DateUtils.todayEpochDay(),
        scheduleMode: RevisionScheduleMode = RevisionScheduleMode.AUTO_WEEKLY_7D
    ): RoutineDayToggleOutcome {
        val clamped = dayIndex.coerceIn(0, Master154Routine.ALL_DAYS.lastIndex)
        return db.withTransaction {
            val current = routineDayDao.getRoutineDay(clamped) ?: RoutineDayStateEntity(dayIndex = clamped)
            val currentVal = current.checklist().getOrNull(itemIndex) ?: false
            val toggled = current.withChecklistItem(itemIndex, !currentVal)
            val allChecked = toggled.checklist().all { it }
            val updated = toggled.copy(
                isCompleted = allChecked,
                completedEpochDay = if (allChecked) todayEpochDay else null
            )
            routineDayDao.upsertRoutineDay(updated)

            if (allChecked && !current.isCompleted) {
                adjustDailyLogCounts(epochDay = todayEpochDay, routineDaysDelta = 1)
            } else if (!allChecked && current.isCompleted) {
                adjustDailyLogCounts(epochDay = current.completedEpochDay ?: todayEpochDay, routineDaysDelta = -1)
            }

            val scheduledTitle = syncRoutineBlockToSyllabusAndRevision(clamped, todayEpochDay, scheduleMode)
            RoutineDayToggleOutcome(
                dayNumber = clamped + 1,
                isNowCompleted = allChecked,
                revisionScheduledForTitle = scheduledTitle
            )
        }
    }

    private suspend fun syncRoutineBlockToSyllabusAndRevision(
        dayIndex: Int,
        todayEpochDay: Long,
        scheduleMode: RevisionScheduleMode
    ): String? {
        val daySpec = Master154Routine.ALL_DAYS.getOrNull(dayIndex) ?: return null
        val block = Master154Routine.MASTER_CHAPTERS.firstOrNull { it.id == daySpec.chapterId } ?: return null
        val blockDays = Master154Routine.DAYS_BY_CHAPTER_ID[block.id].orEmpty()
        val states = routineDayDao.getAllRoutineDays().associateBy { it.dayIndex }
        val blockComplete = blockDays.isNotEmpty() && blockDays.all { d -> states[d.dayIndex]?.isCompleted == true }

        // Sync matching syllabus chapter
        val subjectsById = subjectDao.getAllSubjects().associateBy { it.id }
        val matchingChapter = chapterDao.getAllChapters().firstOrNull { ch ->
            val subName = subjectsById[ch.subjectId]?.name ?: return@firstOrNull false
            Master154Routine.matchesSyllabusChapter(block, subName, ch.paperNumber, ch.title)
        }
        if (matchingChapter != null && matchingChapter.isCompleted != blockComplete) {
            chapterDao.setChapterCompletion(
                chapterId = matchingChapter.id,
                completed = blockComplete,
                completedEpochDay = if (blockComplete) todayEpochDay else null,
                completedTimestamp = if (blockComplete) System.currentTimeMillis() else null
            )
            if (blockComplete) {
                adjustDailyLogCounts(epochDay = todayEpochDay, chaptersDelta = 1)
            } else {
                adjustDailyLogCounts(epochDay = matchingChapter.completedAtEpochDay ?: todayEpochDay, chaptersDelta = -1)
            }
        }

        if (blockComplete) {
            val created = maybeScheduleRevisionInternal(
                chapterKey = block.id,
                chapterTitle = block.title,
                subjectLabel = block.subject,
                sourceDayIndex = dayIndex,
                baseEpochDay = todayEpochDay,
                isManual = false,
                scheduleMode = scheduleMode,
                sourceType = "ROUTINE"
            )
            if (created) return block.title
        }
        return null
    }

    private suspend fun maybeScheduleRevisionInternal(
        chapterKey: String,
        chapterTitle: String,
        subjectLabel: String,
        sourceDayIndex: Int,
        baseEpochDay: Long,
        isManual: Boolean,
        scheduleMode: RevisionScheduleMode,
        sourceType: String
    ): Boolean {
        return when (scheduleMode) {
            RevisionScheduleMode.AUTO_WEEKLY_7D -> {
                if (revisionTaskDao.countPendingForChapter(chapterKey) > 0) return false
                val nextCycle = revisionTaskDao.maxCycleForChapter(chapterKey) + 1
                revisionTaskDao.insertRevisionTasks(
                    listOf(
                        RevisionTaskEntity(
                            chapterId = chapterKey,
                            chapterTitle = chapterTitle,
                            subjectLabel = subjectLabel,
                            sourceDayIndex = sourceDayIndex,
                            intervalDays = 7,
                            dueEpochDay = baseEpochDay + 7L,
                            isDone = false,
                            completedEpochDay = null,
                            isManual = isManual,
                            cycleNumber = nextCycle,
                            isAutoRepeat = true,
                            sourceType = sourceType
                        )
                    )
                )
                true
            }
            RevisionScheduleMode.CLASSIC_SPACED -> {
                if (revisionTaskDao.countForChapter(chapterKey) > 0) return false
                val intervals = listOf(1, 3, 7, 15, 30)
                val tasks = intervals.map { interval ->
                    RevisionTaskEntity(
                        chapterId = chapterKey,
                        chapterTitle = chapterTitle,
                        subjectLabel = subjectLabel,
                        sourceDayIndex = sourceDayIndex,
                        intervalDays = interval,
                        dueEpochDay = baseEpochDay + interval.toLong(),
                        isDone = false,
                        completedEpochDay = null,
                        isManual = isManual,
                        cycleNumber = 1,
                        isAutoRepeat = false,
                        sourceType = sourceType
                    )
                }
                revisionTaskDao.insertRevisionTasks(tasks)
                true
            }
        }
    }

    suspend fun updateDailyNote(dayIndex: Int, note: String) {
        val clamped = dayIndex.coerceIn(0, Master154Routine.ALL_DAYS.lastIndex)
        db.withTransaction {
            val current = routineDayDao.getRoutineDay(clamped) ?: RoutineDayStateEntity(dayIndex = clamped)
            routineDayDao.upsertRoutineDay(current.copy(dailyNote = note))
        }
    }

    suspend fun addStudySeconds(
        dayIndex: Int,
        secondsToAdd: Long,
        todayEpochDay: Long = DateUtils.todayEpochDay()
    ) {
        if (secondsToAdd <= 0L) return
        val clamped = dayIndex.coerceIn(0, Master154Routine.ALL_DAYS.lastIndex)
        db.withTransaction {
            val updatedRows = routineDayDao.incrementStudySeconds(clamped, secondsToAdd)
            if (updatedRows == 0) {
                routineDayDao.upsertRoutineDay(
                    RoutineDayStateEntity(dayIndex = clamped, studySeconds = secondsToAdd)
                )
            }
            val updatedLogRows = dailyStudyLogDao.incrementPomodoroSeconds(todayEpochDay, secondsToAdd)
            if (updatedLogRows == 0) {
                dailyStudyLogDao.upsertLog(
                    DailyStudyLogEntity(
                        epochDay = todayEpochDay,
                        pomodoroSeconds = secondsToAdd
                    )
                )
            }
        }
    }

    suspend fun addOnlineStudySeconds(
        secondsToAdd: Long,
        todayEpochDay: Long = DateUtils.todayEpochDay()
    ) {
        if (secondsToAdd <= 0L) return
        db.withTransaction {
            val updatedLogRows = dailyStudyLogDao.incrementOnlineStudySeconds(todayEpochDay, secondsToAdd)
            if (updatedLogRows == 0) {
                dailyStudyLogDao.upsertLog(
                    DailyStudyLogEntity(
                        epochDay = todayEpochDay,
                        onlineStudySeconds = secondsToAdd
                    )
                )
            }
        }
    }

    private suspend fun adjustDailyLogCounts(
        epochDay: Long,
        chaptersDelta: Int = 0,
        revisionsDelta: Int = 0,
        routineDaysDelta: Int = 0
    ) {
        val current = dailyStudyLogDao.getLog(epochDay) ?: DailyStudyLogEntity(epochDay = epochDay)
        dailyStudyLogDao.upsertLog(
            current.copy(
                chaptersCompleted = (current.chaptersCompleted + chaptersDelta).coerceAtLeast(0),
                revisionsCompleted = (current.revisionsCompleted + revisionsDelta).coerceAtLeast(0),
                routineDaysCompleted = (current.routineDaysCompleted + routineDaysDelta).coerceAtLeast(0)
            )
        )
    }

    suspend fun shiftRoutineByDays(delta: Int) {
        val current = settingsDao.getSettings() ?: ExamSettingsEntity(hasInitializedDefaults = true)
        val updatedShift = (current.shiftDays + delta).coerceAtLeast(0)
        settingsDao.upsertSettings(current.copy(shiftDays = updatedShift))
    }

    suspend fun setRoutineStartDate(epochDay: Long) {
        val current = settingsDao.getSettings() ?: ExamSettingsEntity(hasInitializedDefaults = true)
        settingsDao.upsertSettings(current.copy(routineStartEpochDay = epochDay))
    }

    suspend fun setWeeklyTargetHours(hours: Int) {
        val current = settingsDao.getSettings() ?: ExamSettingsEntity(hasInitializedDefaults = true)
        settingsDao.upsertSettings(current.copy(weeklyTargetHours = hours.coerceIn(1, 80)))
    }

    suspend fun resetRoutineAndLab(todayEpochDay: Long = DateUtils.todayEpochDay()) {
        db.withTransaction {
            routineDayDao.deleteAllRoutineDays()
            extraMissionDao.deleteAllExtraMissions()
            revisionTaskDao.deleteAllRevisionTasks()
            examResultDao.deleteAllExamResults()
            weakTopicDao.deleteAllWeakTopics()
            dailyStudyLogDao.deleteAllLogs()
            chapterDao.resetAllChapterCompletions()
            val current = settingsDao.getSettings() ?: ExamSettingsEntity(hasInitializedDefaults = true)
            settingsDao.upsertSettings(
                current.copy(
                    routineStartEpochDay = todayEpochDay,
                    shiftDays = 0,
                    selectedRoutineDayIndex = 0,
                    lastOpenedEpochDay = todayEpochDay,
                    weeklyTargetHours = 14
                )
            )
        }
    }

    // Extra Daily Missions
    suspend fun addExtraMission(dayIndex: Int, title: String): OperationResult<Long> {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return OperationResult.Error("Mission text cannot be empty.")
        val clamped = dayIndex.coerceIn(0, Master154Routine.ALL_DAYS.lastIndex)
        val id = extraMissionDao.insertExtraMission(
            ExtraMissionEntity(dayIndex = clamped, title = trimmed)
        )
        return OperationResult.Success(id)
    }

    suspend fun toggleExtraMission(id: Long, isDone: Boolean) {
        extraMissionDao.setDone(id, isDone)
    }

    suspend fun deleteExtraMission(id: Long) {
        extraMissionDao.deleteById(id)
    }

    // Weekly / Spaced Revision Scheduler
    suspend fun addRevisionPlanForDay(
        dayIndex: Int,
        todayEpochDay: Long = DateUtils.todayEpochDay(),
        scheduleMode: RevisionScheduleMode = RevisionScheduleMode.AUTO_WEEKLY_7D
    ): OperationResult<String> {
        val daySpec = Master154Routine.ALL_DAYS.getOrNull(dayIndex)
            ?: return OperationResult.Error("Invalid routine day.")
        val block = Master154Routine.MASTER_CHAPTERS.firstOrNull { it.id == daySpec.chapterId }
            ?: return OperationResult.Error("Chapter not found.")
        val created = db.withTransaction {
            maybeScheduleRevisionInternal(
                chapterKey = block.id,
                chapterTitle = block.title,
                subjectLabel = block.subject,
                sourceDayIndex = dayIndex,
                baseEpochDay = todayEpochDay,
                isManual = true,
                scheduleMode = scheduleMode,
                sourceType = "ROUTINE"
            )
        }
        return if (created) {
            OperationResult.Success(block.title)
        } else {
            OperationResult.Error("Revision schedule already exists for \"${block.title}\".")
        }
    }

    suspend fun completeRevisionTask(
        id: Long,
        todayEpochDay: Long = DateUtils.todayEpochDay(),
        scheduleMode: RevisionScheduleMode = RevisionScheduleMode.AUTO_WEEKLY_7D
    ): RevisionCompletionOutcome? {
        return db.withTransaction {
            val task = revisionTaskDao.getById(id) ?: return@withTransaction null
            if (!task.isDone) {
                revisionTaskDao.markDone(id, todayEpochDay)
                adjustDailyLogCounts(epochDay = todayEpochDay, revisionsDelta = 1)
            }
            var nextCycle: Int? = null
            var nextDue: Long? = null
            if (task.isAutoRepeat && scheduleMode == RevisionScheduleMode.AUTO_WEEKLY_7D) {
                val pendingOthers = revisionTaskDao.countPendingForChapter(task.chapterId)
                if (pendingOthers == 0) {
                    val cycle = task.cycleNumber + 1
                    val due = todayEpochDay + 7L
                    revisionTaskDao.insertRevisionTasks(
                        listOf(
                            RevisionTaskEntity(
                                chapterId = task.chapterId,
                                chapterTitle = task.chapterTitle,
                                subjectLabel = task.subjectLabel,
                                sourceDayIndex = task.sourceDayIndex,
                                intervalDays = 7,
                                dueEpochDay = due,
                                isDone = false,
                                completedEpochDay = null,
                                isManual = task.isManual,
                                cycleNumber = cycle,
                                isAutoRepeat = true,
                                sourceType = task.sourceType
                            )
                        )
                    )
                    nextCycle = cycle
                    nextDue = due
                }
            }
            RevisionCompletionOutcome(
                chapterTitle = task.chapterTitle,
                completedCycle = task.cycleNumber,
                nextCycleNumber = nextCycle,
                nextDueEpochDay = nextDue
            )
        }
    }

    suspend fun deleteRevisionTask(id: Long) {
        revisionTaskDao.deleteById(id)
    }

    // Exam & Marks Tracker
    suspend fun addExamResult(
        examName: String,
        subject: String,
        examDateEpochDay: Long,
        obtainedMarks: Double,
        totalMarks: Double
    ): OperationResult<Long> {
        val trimmed = examName.trim()
        if (trimmed.isEmpty()) return OperationResult.Error("Exam name cannot be empty.")
        if (!obtainedMarks.isFinite() || !totalMarks.isFinite() || totalMarks <= 0.0 || obtainedMarks < 0.0 || obtainedMarks > totalMarks) {
            return OperationResult.Error("Obtained marks must be between 0 and total marks.")
        }
        val id = examResultDao.insertExamResult(
            ExamResultEntity(
                examName = trimmed,
                subject = subject,
                examDateEpochDay = examDateEpochDay,
                obtainedMarks = obtainedMarks,
                totalMarks = totalMarks
            )
        )
        return OperationResult.Success(id)
    }

    suspend fun deleteExamResult(id: Long) {
        examResultDao.deleteById(id)
    }

    suspend fun exportExamResultsCsv(): String =
        BackupManager.exportExamResultsCsv(examResultDao.getAllExamResults())

    suspend fun exportDailyStudyReportCsv(): String =
        BackupManager.exportDailyStudyReportCsv(dailyStudyLogDao.getAllLogs())

    // Weak Topic Notebook
    suspend fun addWeakTopic(
        subject: String,
        topicTitle: String,
        problemNote: String,
        todayEpochDay: Long = DateUtils.todayEpochDay()
    ): OperationResult<Long> {
        val trimmed = topicTitle.trim()
        if (trimmed.isEmpty()) return OperationResult.Error("Topic title cannot be empty.")
        val id = weakTopicDao.insertWeakTopic(
            WeakTopicEntity(
                subject = subject,
                topicTitle = trimmed,
                problemNote = problemNote.trim(),
                isResolved = false,
                createdEpochDay = todayEpochDay
            )
        )
        return OperationResult.Success(id)
    }

    suspend fun toggleWeakTopic(id: Long, resolved: Boolean) {
        weakTopicDao.setResolved(id, resolved)
    }

    suspend fun deleteWeakTopic(id: Long) {
        weakTopicDao.deleteById(id)
    }

    suspend fun setExamDeadline(epochDay: Long?, examTitle: String? = null) {
        val current = settingsDao.getSettings() ?: ExamSettingsEntity(hasInitializedDefaults = true)
        settingsDao.upsertSettings(
            current.copy(
                examTitle = examTitle?.trim()?.takeIf { it.isNotEmpty() } ?: current.examTitle,
                examDateEpochDay = epochDay,
                hasInitializedDefaults = true
            )
        )
    }

    suspend fun saveMission(
        missionId: Long? = null,
        title: String,
        startEpochDay: Long,
        endEpochDay: Long,
        targetChapterCount: Int,
        dailyTargetCount: Int,
        chapterIds: List<Long>
    ): OperationResult<Long> {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return OperationResult.Error("Mission title cannot be empty.")
        if (endEpochDay < startEpochDay) {
            return OperationResult.Error("Deadline must be on or after the start date.")
        }
        if (chapterIds.isEmpty()) {
            return OperationResult.Error("Select at least one chapter for this mission.")
        }
        val cleanTarget = targetChapterCount.coerceAtLeast(1)
        val cleanDaily = dailyTargetCount.coerceAtLeast(1)

        val savedId = db.withTransaction {
            val id = if (missionId == null || missionId == 0L) {
                missionDao.insertMission(
                    MissionEntity(
                        title = trimmed,
                        startEpochDay = startEpochDay,
                        endEpochDay = endEpochDay,
                        targetChapterCount = cleanTarget,
                        dailyTargetCount = cleanDaily
                    )
                )
            } else {
                missionDao.updateMission(
                    MissionEntity(
                        id = missionId,
                        title = trimmed,
                        startEpochDay = startEpochDay,
                        endEpochDay = endEpochDay,
                        targetChapterCount = cleanTarget,
                        dailyTargetCount = cleanDaily
                    )
                )
                missionDao.clearMissionChapters(missionId)
                missionId
            }
            missionDao.insertMissionChapters(
                chapterIds.distinct().map { chId ->
                    MissionChapterCrossRef(missionId = id, chapterId = chId)
                }
            )
            id
        }
        return OperationResult.Success(savedId)
    }

    suspend fun deleteMission(mission: MissionEntity) {
        missionDao.deleteMission(mission)
    }

    suspend fun exportBackupJson(): String {
        val settings = settingsDao.getSettings()
        val subjects = subjectDao.getAllSubjects()
        val allChapters = chapterDao.getAllChapters().groupBy { it.subjectId }
        val subjectsWithChapters = subjects.map { subject ->
            SubjectWithChapters(subject = subject, chapters = allChapters[subject.id].orEmpty())
        }
        val missions = missionDao.getAllMissionsWithChapters()
        val routineDays = routineDayDao.getAllRoutineDays()
        val extraMissions = extraMissionDao.getAllExtraMissions()
        val revisionTasks = revisionTaskDao.getAllRevisionTasks()
        val examResults = examResultDao.getAllExamResults()
        val weakTopics = weakTopicDao.getAllWeakTopics()
        val videos = studyVideoDao.getAllStudyVideos()
        val episodes = playlistEpisodeDao.getAllEpisodes()
        val logs = dailyStudyLogDao.getAllLogs()

        return BackupManager.serializeToJson(
            settings = settings,
            subjectsWithChapters = subjectsWithChapters,
            missionsWithChapters = missions,
            routineDays = routineDays,
            extraMissions = extraMissions,
            revisionTasks = revisionTasks,
            examResults = examResults,
            weakTopics = weakTopics,
            studyVideos = videos,
            playlistEpisodes = episodes,
            dailyStudyLogs = logs
        )
    }

    fun validateBackupJson(json: String): OperationResult<BackupPayload> {
        return try {
            OperationResult.Success(BackupManager.parseAndValidate(json))
        } catch (e: Exception) {
            OperationResult.Error(e.message ?: "Invalid backup JSON.")
        }
    }

    suspend fun restoreFromBackup(payload: BackupPayload): OperationResult<Unit> {
        return try {
            db.withTransaction {
                missionDao.deleteAllMissions()
                subjectDao.deleteAllSubjects()
                routineDayDao.deleteAllRoutineDays()
                extraMissionDao.deleteAllExtraMissions()
                revisionTaskDao.deleteAllRevisionTasks()
                examResultDao.deleteAllExamResults()
                weakTopicDao.deleteAllWeakTopics()
                playlistEpisodeDao.deleteAllPlaylistEpisodes()
                studyVideoDao.deleteAllStudyVideos()
                dailyStudyLogDao.deleteAllLogs()

                val legacyToNewChapterId = mutableMapOf<Long, Long>()

                payload.subjects.forEach { bSubject ->
                    val newSubjectId = subjectDao.insertSubject(
                        SubjectEntity(
                            name = bSubject.name,
                            colorKey = bSubject.colorKey,
                            sortOrder = bSubject.sortOrder
                        )
                    )
                    bSubject.chapters.forEach { bChapter ->
                        val newChapterId = chapterDao.insertChapter(
                            ChapterEntity(
                                subjectId = newSubjectId,
                                paperNumber = bChapter.paperNumber,
                                title = bChapter.title,
                                sortOrder = bChapter.sortOrder,
                                isCompleted = bChapter.isCompleted,
                                completedAtEpochDay = bChapter.completedAtEpochDay,
                                completedAtTimestamp = bChapter.completedAtTimestamp
                            )
                        )
                        legacyToNewChapterId[bChapter.legacyId] = newChapterId
                    }
                }

                payload.missions.forEach { bMission ->
                    val newMissionId = missionDao.insertMission(
                        MissionEntity(
                            title = bMission.title,
                            startEpochDay = bMission.startEpochDay,
                            endEpochDay = bMission.endEpochDay,
                            targetChapterCount = bMission.targetChapterCount,
                            dailyTargetCount = bMission.dailyTargetCount,
                            createdAtTimestamp = bMission.createdAtTimestamp
                        )
                    )
                    val refs = bMission.chapterLegacyIds
                        .mapNotNull { legacyId -> legacyToNewChapterId[legacyId] }
                        .distinct()
                        .map { newChId ->
                            MissionChapterCrossRef(missionId = newMissionId, chapterId = newChId)
                        }
                    if (refs.isNotEmpty()) {
                        missionDao.insertMissionChapters(refs)
                    }
                }

                if (payload.routineDays.isNotEmpty()) {
                    routineDayDao.upsertRoutineDays(payload.routineDays)
                }
                if (payload.extraMissions.isNotEmpty()) {
                    extraMissionDao.insertExtraMissions(payload.extraMissions)
                }
                if (payload.revisionTasks.isNotEmpty()) {
                    revisionTaskDao.insertRevisionTasks(payload.revisionTasks)
                }
                if (payload.examResults.isNotEmpty()) {
                    examResultDao.insertExamResults(payload.examResults)
                }
                if (payload.weakTopics.isNotEmpty()) {
                    weakTopicDao.insertWeakTopics(payload.weakTopics)
                }

                val urlToNewCourseId = mutableMapOf<String, Long>()
                payload.studyVideos.forEach { sv ->
                    val newVideoId = studyVideoDao.insertStudyVideo(sv.copy(id = 0L))
                    urlToNewCourseId[sv.originalUrl] = newVideoId
                }

                val episodesToInsert = payload.playlistEpisodes.mapNotNull { ep ->
                    val newParentId = urlToNewCourseId[ep.courseOriginalUrl] ?: return@mapNotNull null
                    PlaylistEpisodeEntity(
                        studyVideoId = newParentId,
                        videoId = ep.videoId,
                        episodeIndex = ep.episodeIndex,
                        title = ep.title,
                        durationText = ep.durationText,
                        isWatched = ep.isWatched
                    )
                }
                if (episodesToInsert.isNotEmpty()) {
                    playlistEpisodeDao.insertEpisodes(episodesToInsert)
                }

                if (payload.dailyStudyLogs.isNotEmpty()) {
                    dailyStudyLogDao.upsertLogs(payload.dailyStudyLogs)
                }

                settingsDao.upsertSettings(
                    ExamSettingsEntity(
                        id = 1,
                        examTitle = payload.examTitle,
                        examDateEpochDay = payload.examDateEpochDay,
                        hasInitializedDefaults = true,
                        routineStartEpochDay = payload.routineStartEpochDay,
                        shiftDays = payload.shiftDays,
                        selectedRoutineDayIndex = payload.selectedRoutineDayIndex,
                        lastOpenedEpochDay = DateUtils.todayEpochDay(),
                        weeklyTargetHours = payload.weeklyTargetHours
                    )
                )
            }
            OperationResult.Success(Unit)
        } catch (e: Exception) {
            OperationResult.Error("Restore failed: ${e.message ?: "Unexpected database error"}")
        }
    }
}
