package com.kaeru.app.tracking

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kaeru.app.tracking.database.TrackingDao
import com.kaeru.app.tracking.database.TrackingEntity
import com.kaeru.app.ui.screens.settings.KaeruThemeMode
import com.kaeru.app.ui.theme.KaeruPaletteStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.kaeru.app.data.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import com.kaeru.app.data.BackupData
import com.kaeru.app.data.utils.GithubRelease
import kotlinx.coroutines.Job
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.kaeru.app.AppDestinations
import com.kaeru.app.R
import com.kaeru.app.data.utils.UpdateWorker
import com.kaeru.app.tracking.database.BackupLog
import com.kaeru.app.tracking.database.BackupLogDao
import com.kaeru.app.tracking.utils.TrackingCarrier
import com.kaeru.app.tracking.utils.isDeliveredStatus
import com.kaeru.app.ui.screens.TrackingFilter
import com.kaeru.app.ui.screens.settings.SYSTEM_DEFAULT
import java.util.concurrent.TimeUnit
import java.time.Instant
import java.time.ZoneId
import java.time.LocalDate
import java.time.DayOfWeek
import kotlinx.coroutines.flow.*
import com.kaeru.app.ui.screens.KaeruStatPeriod
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.serialization.json.Json

class TrackingViewModel(
    application: Application,
    private val repository: TrackingRepository,
    private val dao: TrackingDao,
    private val backupLogDao: BackupLogDao
) : AndroidViewModel(application) {
    private val jsonParser = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val _updateRelease = MutableStateFlow<GithubRelease?>(null)
    val updateRelease = _updateRelease.asStateFlow()
    fun setUpdateRelease(release: GithubRelease?) {
        _updateRelease.value = release
        val now = System.currentTimeMillis()
        _lastUpdateCheck.value = now
        prefs.edit().putLong("last_update_check", now).apply()
    }
    private val userPrefs = UserPreferences(application)
    val userName: StateFlow<String> = userPrefs.userName
        .map { name ->
            name.ifBlank { "Usuário" }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = "Usuário"
        )
    val userBio: StateFlow<String> = userPrefs.userBio
        .map { bio ->
            bio.ifBlank { "Bio" }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = "Bio"
        )
    val userAvatar = userPrefs.userAvatar

    val historyList: StateFlow<List<TrackingEntity>> = dao.getAllTracking()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val stats = historyList.map { list ->
        val deliveredCount = list.count { item ->
            item.lastStatus.isDeliveredStatus()
        }

        val inTransitCount = list.size - deliveredCount

        Pair(inTransitCount, deliveredCount)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = Pair(0, 0)
    )

    fun updateProfile(name: String, bio: String) {
        userPrefs.saveName(name)
        userPrefs.saveBio(bio)
    }

    fun setGoogleAvatar(url: String?) {
        userPrefs.saveAvatar(url)
    }
    private val prefs = application.getSharedPreferences("kaeru_prefs", Context.MODE_PRIVATE)
    private val _lastUpdateCheck = MutableStateFlow(prefs.getLong("last_update_check", 0L))
    val lastUpdateCheck: StateFlow<Long> = _lastUpdateCheck.asStateFlow()
    private val _themeMode = MutableStateFlow(
        KaeruThemeMode.valueOf(prefs.getString("theme_mode", KaeruThemeMode.SYSTEM.name) ?: KaeruThemeMode.SYSTEM.name)
    )
    val themeMode: StateFlow<KaeruThemeMode> = _themeMode.asStateFlow()
    private val _currentThemeColor = MutableStateFlow(prefs.getInt("theme_color", 0xFF006C4C.toInt()))
    val currentThemeColor: StateFlow<Int> = _currentThemeColor.asStateFlow()
    private val _isAmoled = MutableStateFlow(prefs.getBoolean("is_amoled", false))
    val isAmoled: StateFlow<Boolean> = _isAmoled.asStateFlow()
    private val _paletteStyle = MutableStateFlow(
        prefs.getString("palette_style", null)
            ?.let { name -> runCatching { KaeruPaletteStyle.valueOf(name) }.getOrNull() }
            ?: KaeruPaletteStyle.TONAL_SPOT
    )
    val paletteStyle: StateFlow<KaeruPaletteStyle> = _paletteStyle.asStateFlow()
    fun setThemeMode(mode: KaeruThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString("theme_mode", mode.name).apply()
    }
    fun setThemeColor(colorInt: Int) {
        _currentThemeColor.value = colorInt
        prefs.edit().putInt("theme_color", colorInt).apply()
    }
    fun toggleAmoled(enabled: Boolean) {
        _isAmoled.value = enabled
        prefs.edit().putBoolean("is_amoled", enabled).apply()
    }
    fun setPaletteStyle(style: KaeruPaletteStyle) {
        _paletteStyle.value = style
        prefs.edit().putString("palette_style", style.name).apply()
    }
    private val _checkUpdatesOnStart = MutableStateFlow(prefs.getBoolean("check_updates_start", true))
    val checkUpdatesOnStart: StateFlow<Boolean> = _checkUpdatesOnStart.asStateFlow()
    fun toggleCheckUpdatesOnStart(enabled: Boolean) {
        _checkUpdatesOnStart.value = enabled
        prefs.edit().putBoolean("check_updates_start", enabled).apply()
        val context = getApplication<Application>()
        if (enabled) {
            scheduleUpdateWorker(context)
        } else {
            WorkManager.getInstance(context).cancelUniqueWork("KaeruUpdateWorker")
        }
    }

    private val _updateNotifications = MutableStateFlow(prefs.getBoolean("check_updates_notifications", true))
    val updateNotifications: StateFlow<Boolean> = _updateNotifications.asStateFlow()
    fun toggleUpdateNotifications(enabled: Boolean) {
        _updateNotifications.value = enabled
        prefs.edit().putBoolean("check_updates_notifications", enabled).apply()
    }
    var trackingResult by mutableStateOf<TrackingResponse?>(null)
    var isLoading by mutableStateOf(false)
    var trackingError by mutableStateOf<TrackingError?>(null)
        private set

    fun clearTrackingError() {
        trackingError = null
    }
    var showSaveDialog by mutableStateOf(false)
    var packageDescription by mutableStateOf("")
    private val _isSwipeToDeleteEnabled = MutableStateFlow(prefs.getBoolean("swipe_to_delete", false))
    val isSwipeToDeleteEnabled: StateFlow<Boolean> = _isSwipeToDeleteEnabled.asStateFlow()
    var showCpfDialog by mutableStateOf(false)
    var pendingJtCode by mutableStateOf("")
    var currentCpf by mutableStateOf<String?>(null)

    fun clearSessionCpf() {
        currentCpf = null
        trackingResult = null
        trackingError = null
        showCpfDialog = false
        showMagalogCpfDialog = false
        pendingJtCode = ""
        pendingMagalogCode = ""
        pendingMagalogCarrier = ""
    }
    var showMagalogCpfDialog by mutableStateOf(false)
    private var pendingMagalogCode by mutableStateOf("")
    private var pendingMagalogCarrier by mutableStateOf("")

    fun toggleSwipeToDelete(enabled: Boolean) {
        _isSwipeToDeleteEnabled.value = enabled
        prefs.edit().putBoolean("swipe_to_delete", enabled).apply()
    }
    private val _isSlimNav = MutableStateFlow(prefs.getBoolean("slim_navbar", false))
    val isSlimNav: StateFlow<Boolean> = _isSlimNav.asStateFlow()

    fun toggleSlimNav(enabled: Boolean) {
        _isSlimNav.value = enabled
        prefs.edit().putBoolean("slim_navbar", enabled).apply()
    }

    private val _floatingNavBar = MutableStateFlow(prefs.getBoolean("floating_nav_bar", false))
    val floatingNavBar: StateFlow<Boolean> = _floatingNavBar.asStateFlow()

    fun toggleFloatingNavBar(enabled: Boolean) {
        _floatingNavBar.value = enabled
        prefs.edit().putBoolean("floating_nav_bar", enabled).apply()
    }

    private val _floatingTopBar = MutableStateFlow(prefs.getBoolean("floating_top_bar", false))
    val floatingTopBar: StateFlow<Boolean> = _floatingTopBar.asStateFlow()

    fun toggleFloatingTopBar(enabled: Boolean) {
        _floatingTopBar.value = enabled
        prefs.edit().putBoolean("floating_top_bar", enabled).apply()
    }

    private val _defaultOpenTab = MutableStateFlow(
        runCatching {
            AppDestinations.valueOf(
                prefs.getString("default_tab", AppDestinations.HISTORY.name)
                    ?: AppDestinations.HISTORY.name
            )
        }.getOrDefault(AppDestinations.HISTORY).let { tab ->
            if (tab == AppDestinations.SETTINGS) AppDestinations.HISTORY else tab
        }
    )
    val defaultOpenTab: StateFlow<AppDestinations> = _defaultOpenTab.asStateFlow()

    fun setDefaultTab(tab: AppDestinations) {
        if (tab == AppDestinations.SETTINGS) return
        _defaultOpenTab.value = tab
        prefs.edit().putString("default_tab", tab.name).apply()
    }
    private val _defaultHistoryFilter = MutableStateFlow(
        TrackingFilter.valueOf(prefs.getString("default_filter", TrackingFilter.IN_TRANSIT.name) ?: TrackingFilter.IN_TRANSIT.name)
    )
    val defaultHistoryFilter: StateFlow<TrackingFilter> = _defaultHistoryFilter.asStateFlow()

    fun setDefaultHistoryFilter(filter: TrackingFilter) {
        _defaultHistoryFilter.value = filter
        prefs.edit().putString("default_filter", filter.name).apply()
    }

    fun submitMagalogCpf(cpfDigits: String) {
        showMagalogCpfDialog = false
        trackingError = null
        if (pendingMagalogCode.isNotBlank() && cpfDigits.isNotBlank()) {
            trackPackage(code = pendingMagalogCode, carrier = pendingMagalogCarrier, providedCpf = cpfDigits)
        }
    }

    private var searchJob: Job? = null
    @Volatile private var restoreGeneration = 0
    fun trackPackage(
        code: String,
        carrier: String = "Auto",
        providedCpf: String? = null,
        allowSavedCpf: Boolean = true
    ) {
        searchJob?.cancel()
        trackingError = null
        trackingResult = null
        showCpfDialog = false
        showMagalogCpfDialog = false
        pendingJtCode = ""
        pendingMagalogCode = ""
        pendingMagalogCarrier = ""
        val cleanCode = code.trim()

        val savedItem = historyList.value.find { it.code == cleanCode }
        val savedCpf = if (allowSavedCpf) savedItem?.cpf else null
        val restoreGenerationAtStart = restoreGeneration
        val resolvedCarrier = if (carrier == "Auto") savedItem?.carrier ?: "Auto" else carrier

        if (resolvedCarrier == "Auto" && !repository.isCarrierSupported(cleanCode)) {
            trackingError = TrackingError.UNSUPPORTED_CODE
            isLoading = false
            return
        }
        isLoading = true
        searchJob = viewModelScope.launch {
            var resolvedCpf = providedCpf
            val isMagalogManual = resolvedCarrier.equals("Magalog", ignoreCase = true) && !cleanCode.startsWith("MLG")
            val isNumericCode = cleanCode.length >= 10 && cleanCode.all { it.isDigit() }

            if (isMagalogManual && providedCpf.isNullOrBlank()) {
                pendingMagalogCode = cleanCode
                pendingMagalogCarrier = resolvedCarrier
                showMagalogCpfDialog = true
                isLoading = false
                return@launch
            }

            if (!providedCpf.isNullOrBlank()) {
                resolvedCpf = providedCpf
                currentCpf = providedCpf
            }
            else if (isNumericCode) {
                val cpfToUse = savedCpf ?: currentCpf
                if (cpfToUse.isNullOrEmpty()) {
                    pendingJtCode = cleanCode
                    showCpfDialog = true
                    isLoading = false
                    return@launch
                }
                resolvedCpf = cpfToUse
                currentCpf = cpfToUse
            }
            else if (isMagalogManual) {
                val cpfToUse = savedCpf ?: currentCpf
                if (cpfToUse.isNullOrEmpty()) {
                    pendingMagalogCode = cleanCode
                    pendingMagalogCarrier = resolvedCarrier
                    showMagalogCpfDialog = true
                    isLoading = false
                    return@launch
                }
                resolvedCpf = cpfToUse
                currentCpf = cpfToUse
            }

            val isAlreadyDelivered = savedItem?.lastStatus?.isDeliveredStatus() ?: false
            if (isAlreadyDelivered) {
                val cached = TrackingCache.get(cleanCode)
                if (cached != null) {
                    cached.carrier =
                        resolvedCarrier
                    trackingResult = cached
                } else {
                    trackingResult = TrackingResponse(
                        tracking_code = cleanCode,
                        events = listOf(
                            TrackingEvent(
                                status = savedItem?.lastStatus,
                                date = savedItem?.lastDate?.substringBefore(" ") ?: "",
                                time = savedItem?.lastDate?.substringAfter(" ") ?: "",
                                location = "Histórico Local",
                                subStatus = null
                            )
                        ),
                        carrier = resolvedCarrier
                    )
                }
                isLoading = false
                return@launch
            }

            try {
                val response = repository.trackPackage(
                    cleanCode,
                    forceRefresh = true,
                    carrier = resolvedCarrier,
                    cpf = resolvedCpf
                )

                if (response != null) {
                    response.carrier =
                        resolvedCarrier
                    trackingResult = response
                    updateHistoryStatusIfExists(
                        code = cleanCode,
                        response = response,
                        expectedSavedAt = savedItem?.savedAt,
                        expectedUpdatedAt = savedItem?.updatedAt,
                        expectedRestoreGeneration = restoreGenerationAtStart,
                        cpfToPersist = resolvedCpf
                    )
                } else {
                    if (isNumericCode && providedCpf != null) {
                        trackingError = TrackingError.INVALID_CPF
                        if (isMagalogManual) {
                            pendingMagalogCode = cleanCode
                            pendingMagalogCarrier = resolvedCarrier
                            showMagalogCpfDialog = true
                        } else {
                            pendingJtCode = cleanCode
                            showCpfDialog = true
                        }
                    } else {
                        trackingError = TrackingError.NOT_FOUND
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                e.printStackTrace()
                trackingError = if (e is IOException) TrackingError.NETWORK else TrackingError.UNKNOWN
            }
            isLoading = false
        }
    }

    fun submitCpfAndTrack(cpfDigitado: String) {
        showCpfDialog = false
        trackingError = null
        val codeToTrack = pendingJtCode
        if (codeToTrack.isNotEmpty() && cpfDigitado.isNotEmpty()) {
            trackPackage(code = codeToTrack, providedCpf = cpfDigitado)
        }
    }

    companion object {
        fun scheduleTrackingWorker(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val periodicRequest = PeriodicWorkRequestBuilder<TrackingWorker>(
                20, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    15, TimeUnit.MINUTES
                )
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "KaeruTrackingWorker",
                ExistingPeriodicWorkPolicy.UPDATE,
                periodicRequest
            )
        }

        fun scheduleUpdateWorker(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val periodicRequest = PeriodicWorkRequestBuilder<UpdateWorker>(
                1, TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "KaeruUpdateWorker",
                ExistingPeriodicWorkPolicy.KEEP,
                periodicRequest
            )
        }
    }

    fun saveTracking(context: Context) {
        val currentResult = trackingResult ?: return
        val currentCode = currentResult.tracking_code ?: return
        val lastEvent = currentResult.events?.firstOrNull()
        val firstEvent = currentResult.events?.lastOrNull()

        viewModelScope.launch {
            val entity = TrackingEntity(
                code = currentCode,
                description = packageDescription.ifBlank { "Encomenda Sem Nome" },
                lastStatus = lastEvent?.status ?: "Aguardando",
                lastDate = lastEvent?.date ?: "",
                firstDate = firstEvent?.date ?: "",
                cpf = currentCpf,
                carrier = currentResult.carrier
            )
            dao.insertTracking(entity)

            scheduleTrackingWorker(context)

            showSaveDialog = false
            packageDescription = ""
        }
    }

    fun updatePackageDescription(code: String, newName: String) {
        viewModelScope.launch {
            dao.updateDescription(code, newName)
        }
    }
    fun deleteTracking(code: String) {
        viewModelScope.launch {
            dao.deleteTracking(code)
        }
    }
    fun restoreTracking(item: TrackingEntity) {
        viewModelScope.launch {
            dao.insertTracking(item)
        }
    }
    private val _undoDeleteEvent = MutableSharedFlow<List<TrackingEntity>>()
    val undoDeleteEvent = _undoDeleteEvent.asSharedFlow()

    fun restorePackages(packages: List<TrackingEntity>) {
        viewModelScope.launch {
            dao.insertAll(packages)
        }
    }

    var isRefreshing by mutableStateOf(false)

    private val _selectedPackages = MutableStateFlow<Set<String>>(emptySet())
    val selectedPackages: StateFlow<Set<String>> = _selectedPackages.asStateFlow()

    fun togglePackageSelection(code: String) {
        val currentSet = _selectedPackages.value.toMutableSet()
        if (currentSet.contains(code)) {
            currentSet.remove(code)
        } else {
            currentSet.add(code)
        }
        _selectedPackages.value = currentSet
    }

    fun clearSelection() {
        _selectedPackages.value = emptySet()
    }
    fun refreshSelectedPackages() {
        val codes = _selectedPackages.value
        if (codes.isEmpty()) return

        viewModelScope.launch {
            isRefreshing = true
            val toRefresh = historyList.value.filter { it.code in codes }

            toRefresh.map { encomenda ->
                async(Dispatchers.IO) {
                    val generationAtStart = restoreGeneration
                    try {
                        val response = repository.trackPackage(encomenda.code, forceRefresh = true, carrier = encomenda.carrier, cpf = encomenda.cpf)
                        if (response != null) {
                            response.carrier = encomenda.carrier
                            updateHistoryStatusIfExists(
                                code = encomenda.code,
                                response = response,
                                expectedSavedAt = encomenda.savedAt,
                                expectedUpdatedAt = encomenda.updatedAt,
                                expectedRestoreGeneration = generationAtStart,
                                cpfToPersist = null
                            )
                        }
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (e: Exception) { e.printStackTrace() }
                }
            }.awaitAll()

            isRefreshing = false
            clearSelection()
        }
    }

    fun deleteSelectedPackages() {
        val codes = _selectedPackages.value
        if (codes.isEmpty()) return

        viewModelScope.launch {
            val itemsToDelete = historyList.value.filter { it.code in codes }

            codes.forEach { dao.deleteTracking(it) }
            clearSelection()

            _undoDeleteEvent.emit(itemsToDelete)
        }
    }

    fun selectAllPackages(allVisibleCodes: List<String>) {
        if (_selectedPackages.value.size == allVisibleCodes.size) {
            _selectedPackages.value = emptySet()
        } else {
            _selectedPackages.value = allVisibleCodes.toSet()
        }
    }
    fun toggleNotifications(code: String, currentStatus: Boolean) {
        viewModelScope.launch {
            dao.updateNotificationStatus(code, !currentStatus)
        }
    }
    private suspend fun updateHistoryStatusIfExists(
        code: String,
        response: TrackingResponse,
        expectedSavedAt: Long?,
        expectedUpdatedAt: Long?,
        expectedRestoreGeneration: Int,
        cpfToPersist: String?
    ) {
        // Only update packages that were already saved when this lookup started.
        if (expectedSavedAt == null || expectedUpdatedAt == null) return
        val currentItem = dao.getTrackingById(code) ?: return
        // A restore may have replaced this row while the lookup was in flight.
        if (currentItem.savedAt != expectedSavedAt) return
        if (currentItem.updatedAt != expectedUpdatedAt) return
        if (restoreGeneration != expectedRestoreGeneration) return
        val latestEvent = response.events?.firstOrNull() ?: return
        val firstEvent = response.events?.lastOrNull() ?: return

        val newLastStatus = latestEvent.status ?: currentItem.lastStatus
        val newLastDate = "${latestEvent.date ?: ""} ${latestEvent.time ?: ""}".trim()
        val newFirstDate = "${firstEvent.date ?: ""} ${firstEvent.time ?: ""}".trim()
        val trackingChanged = newLastStatus != currentItem.lastStatus ||
            newLastDate != currentItem.lastDate ||
            newFirstDate != currentItem.firstDate ||
            response.carrier != currentItem.carrier
        val newUpdatedAt = if (trackingChanged) System.currentTimeMillis() else currentItem.updatedAt
        dao.updateTrackingDetailsIfUnchanged(
            code = code,
            lastStatus = newLastStatus,
            lastDate = newLastDate,
            firstDate = newFirstDate,
            cpf = cpfToPersist,
            carrier = response.carrier,
            updatedAt = newUpdatedAt,
            expectedSavedAt = expectedSavedAt,
            expectedUpdatedAt = expectedUpdatedAt
        )
    }

    fun openSaveDialog() {
        showSaveDialog = true
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val currentName = userName.first()
                val currentBio = userBio.first()
                val currentHistory = historyList.first()
                val backup = BackupData(
                    userName = currentName,
                    userBio = currentBio,
                    history = currentHistory
                )

                val jsonString = jsonParser.encodeToString(backup)

                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { outputStream ->
                    outputStream.write(jsonString.toByteArray())
                }

                logBackupEvent(
                    type = "LOCAL",
                    action = "BACKUP",
                    fileName = "${System.currentTimeMillis()}.json"
                )
                launch(Dispatchers.Main) {
                }

            } catch (e: Exception) {
                e.printStackTrace()
                launch(Dispatchers.Main) {
                }
            }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val contentResolver = getApplication<Application>().contentResolver
                val stringBuilder = StringBuilder()

                contentResolver.openInputStream(uri)?.use { inputStream ->
                    BufferedReader(InputStreamReader(inputStream)).use { reader ->
                        var line: String? = reader.readLine()
                        while (line != null) {
                            stringBuilder.append(line)
                            line = reader.readLine()
                        }
                    }
                }

                val jsonString = stringBuilder.toString()
                val backup = jsonParser.decodeFromString<BackupData>(jsonString)

                userPrefs.saveName(backup.userName)
                userPrefs.saveBio(backup.userBio)
                if (backup.history.isNotEmpty()) {
                    dao.insertAll(backup.history)
                    scheduleTrackingWorker(getApplication<Application>().applicationContext)
                }

                launch(Dispatchers.Main) {
                }

            } catch (e: Exception) {
                e.printStackTrace()
                launch(Dispatchers.Main) {
                }
            }
        }
    }

    suspend fun exportDatabaseToJson(): String {
        val currentName = userName.first()
        val currentBio = userBio.first()
        val currentHistory = historyList.first()

        val backup = BackupData(
            userName = currentName,
            userBio = currentBio,
            history = currentHistory
        )
        return jsonParser.encodeToString(backup)
    }

    suspend fun importJsonToDatabase(jsonString: String): Boolean {
        val backup = try {
            jsonParser.decodeFromString<BackupData>(jsonString)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        }

        try {
            if (backup.history.isNotEmpty()) {
                dao.replaceAllTracking(backup.history)
            } else {
                dao.deleteAllTracking()
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        }

        restoreGeneration++
        // The history is already committed; complete the remaining steps even if the
        // caller is cancelled so we never report failure for an applied restore.
        withContext(NonCancellable) {
            try {
                userPrefs.saveName(backup.userName)
                userPrefs.saveBio(backup.userBio)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            try {
                scheduleTrackingWorker(getApplication<Application>().applicationContext)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return true
    }

    private val _appLanguage = MutableStateFlow(SYSTEM_DEFAULT)
    val appLanguage = _appLanguage.asStateFlow()
    fun setLanguage(languageCode: String) {
        userPrefs.saveLanguage(languageCode)
        _appLanguage.value = languageCode
        val appLocale: LocaleListCompat = if (languageCode == SYSTEM_DEFAULT) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(languageCode)
        }
        AppCompatDelegate.setApplicationLocales(appLocale)
    }

    private val _selectedStatPeriod = MutableStateFlow(KaeruStatPeriod.YEAR)
    val selectedStatPeriod: StateFlow<KaeruStatPeriod> = _selectedStatPeriod.asStateFlow()

    fun setStatPeriod(period: KaeruStatPeriod) {
        _selectedStatPeriod.value = period
    }

    val chartData: StateFlow<Pair<List<String>, List<Int>>> = combine(
        dao.getAllTrackingDates(),
        _selectedStatPeriod
    ) { datesLong, period ->
        val dates = datesLong.map {
            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()
        }
        val today = LocalDate.now()
        val res = application.resources

        val result: Pair<List<String>, List<Int>> = when (period) {
            KaeruStatPeriod.WEEK -> {
                val startOfWeek = today.with(DayOfWeek.MONDAY)
                val labels = listOf(
                    res.getString(R.string.day_mon),
                    res.getString(R.string.day_tue),
                    res.getString(R.string.day_wed),
                    res.getString(R.string.day_thu),
                    res.getString(R.string.day_fri),
                    res.getString(R.string.day_sat),
                    res.getString(R.string.day_sun)
                )
                val counts = MutableList(7) { 0 }

                dates.filter { !it.isBefore(startOfWeek) && !it.isAfter(startOfWeek.plusDays(6)) }
                    .forEach { date ->
                        val dayIndex = date.dayOfWeek.value - 1
                        counts[dayIndex]++
                    }
                Pair(labels, counts.toList())
            }

            KaeruStatPeriod.MONTH -> {
                val labels = listOf(
                    res.getString(R.string.week_1),
                    res.getString(R.string.week_2),
                    res.getString(R.string.week_3),
                    res.getString(R.string.week_4)
                )
                val counts = MutableList(4) { 0 }

                dates.filter { it.year == today.year && it.month == today.month }
                    .forEach { date ->
                        val weekIndex = when (date.dayOfMonth) {
                            in 1..7 -> 0
                            in 8..14 -> 1
                            in 15..21 -> 2
                            else -> 3
                        }
                        counts[weekIndex]++
                    }
                Pair(labels, counts.toList())
            }

            KaeruStatPeriod.YEAR -> {
                val labels = (1..12).map { it.toString().padStart(2, '0') }
                val counts = MutableList(12) { 0 }

                dates.filter { it.year == today.year }
                    .forEach { date ->
                        val monthIndex = date.monthValue - 1
                        counts[monthIndex]++
                    }
                Pair(labels, counts.toList())
            }
        }
        result
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = Pair(emptyList(), emptyList())
    )

    val carrierEfficiency: StateFlow<List<CarrierAvg>> = dao.getAllTracking()
        .map { items ->
            items
                .filter { it.lastStatus.isDeliveredStatus() }
                .groupBy { TrackingCarrier.fromCode(it.code) }
                .filterKeys { it != TrackingCarrier.UNKNOWN }
                .mapNotNull { (carrier, packageList) ->
                    val validPackages = packageList.filter {
                        !it.firstDate.isNullOrBlank() && it.lastDate.isNotBlank()
                    }
                    if (validPackages.isEmpty()) return@mapNotNull null
                    val totalDays = validPackages.sumOf { pkg ->
                        val startMillis = parseDateStringToMillis(pkg.firstDate!!)
                        val endMillis = parseDateStringToMillis(pkg.lastDate)
                        if (startMillis > 0L && endMillis > 0L) {
                            TimeUnit.MILLISECONDS.toDays(endMillis - startMillis).coerceAtLeast(1L)
                        } else {
                            1L
                        }
                    }
                    val avg = (totalDays / validPackages.size).toInt().coerceAtLeast(1)

                    CarrierAvg(carrier, avg)
                }
                .sortedBy { it.avgDays }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
    val backupLogs = backupLogDao.getAllLogs().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun logBackupEvent(type: String, action: String, fileName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            backupLogDao.insertLog(BackupLog(type = type, action = action, fileName = fileName))
        }
    }

    fun clearBackupHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            backupLogDao.clearHistory()
        }
    }
}

private fun parseDateStringToMillis(dateStr: String): Long {
    if (dateStr.isBlank()) return 0L
    val cleanDate = dateStr.trim()
    val possibleFormats = listOf(
        "dd/MM/yyyy HH:mm:ss",
        "dd/MM/yyyy HH:mm",
        "dd/MM/yyyy",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd"
    )

    for (format in possibleFormats) {
        try {
            val sdf = SimpleDateFormat(format, Locale.getDefault())
            val parsedDate = sdf.parse(cleanDate)
            if (parsedDate != null) {
                return parsedDate.time
            }
        } catch (e: Exception) {
            continue
        }
    }

    return 0L
}

data class CarrierAvg(val carrier: TrackingCarrier, val avgDays: Int)