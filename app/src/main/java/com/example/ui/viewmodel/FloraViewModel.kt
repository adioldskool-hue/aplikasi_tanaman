package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AnalyticsSummary
import com.example.data.model.CheckLogUiItem
import com.example.data.model.ConditionStatus
import com.example.data.model.DailyProductivityStat
import com.example.data.model.EmployeePerformanceStat
import com.example.data.model.Plant
import com.example.data.model.PlantStatus
import com.example.data.model.PlantUiItem
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.ZoneStat
import com.example.data.network.NetworkMonitor
import com.example.data.repository.FloraRepository
import com.example.notifications.NotificationScheduler
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class PlantFilter(val label: String) {
    ALL("Semua"),
    OVERDUE("Terlewat"),
    DUE_SOON("Perlu Rawat"),
    HEALTHY("Sehat")
}

@OptIn(ExperimentalCoroutinesApi::class)
class FloraViewModel(
    private val repository: FloraRepository,
    private val networkMonitor: NetworkMonitor,
    private val notificationScheduler: NotificationScheduler,
    private val currentUser: FirebaseUser
) : ViewModel() {

    private val uid = currentUser.uid
    private val displayName = currentUser.displayName?.takeIf { it.isNotBlank() }
        ?: currentUser.email?.substringBefore("@")
        ?: "Petugas Lapangan"

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    val tickerNowMs: StateFlow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(30_000L)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = System.currentTimeMillis()
    )

    val isAdmin: StateFlow<Boolean> = repository.observeIsAdmin(uid)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = currentUser.isEmailVerified &&
                currentUser.email.equals(FloraRepository.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
        )

    val plantsState: StateFlow<UiState<List<PlantUiItem>>> = isAdmin
        .flatMapLatest { adminFlag ->
            repository.observePlants(uid, adminFlag)
                .map<List<PlantUiItem>, UiState<List<PlantUiItem>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing plants", rootError)
                    emit(UiState.Error(rootError.message ?: "Gagal memuat data tanaman"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val checkLogsState: StateFlow<UiState<List<CheckLogUiItem>>> = isAdmin
        .flatMapLatest { adminFlag ->
            repository.observeCheckLogs(uid, adminFlag)
                .map<List<CheckLogUiItem>, UiState<List<CheckLogUiItem>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing check logs", rootError)
                    emit(UiState.Error(rootError.message ?: "Gagal memuat riwayat ceklist"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val employeesState: StateFlow<UiState<List<UserProfile>>> = isAdmin
        .flatMapLatest { adminFlag ->
            repository.observeEmployees(uid, adminFlag)
                .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing employees", rootError)
                    emit(UiState.Error(rootError.message ?: "Gagal memuat data karyawan"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val pendingSyncCount: StateFlow<Int> = combine(plantsState, checkLogsState) { plantsUi, logsUi ->
        val pCount = (plantsUi as? UiState.Success)?.data?.count { it.hasPendingSync } ?: 0
        val lCount = (logsUi as? UiState.Success)?.data?.count { it.hasPendingSync } ?: 0
        pCount + lCount
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = 0
    )

    val analyticsSummary: StateFlow<AnalyticsSummary> = combine(
        plantsState,
        checkLogsState,
        employeesState,
        tickerNowMs
    ) { plantsUi, logsUi, employeesUi, nowMs ->
        val plants = (plantsUi as? UiState.Success)?.data?.map { it.plant }.orEmpty()
        val logs = (logsUi as? UiState.Success)?.data?.map { it.log }.orEmpty()
        val employees = (employeesUi as? UiState.Success)?.data.orEmpty()
        computeAnalytics(plants, logs, employees, nowMs)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = AnalyticsSummary()
    )

    private val _selectedFilter = MutableStateFlow(PlantFilter.ALL)
    val selectedFilter: StateFlow<PlantFilter> = _selectedFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeChecklistPlant = MutableStateFlow<Plant?>(null)
    val activeChecklistPlant: StateFlow<Plant?> = _activeChecklistPlant.asStateFlow()

    private val _unregisteredScannedBarcode = MutableStateFlow<String?>(null)
    val unregisteredScannedBarcode: StateFlow<String?> = _unregisteredScannedBarcode.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            notificationScheduler.schedulePeriodicChecks()
            repository.ensureUserProfile(currentUser, isAdmin.value)
        }
    }

    fun setFilter(filter: PlantFilter) {
        _selectedFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openChecklistForPlant(plant: Plant) {
        _activeChecklistPlant.value = plant
    }

    fun dismissChecklist() {
        _activeChecklistPlant.value = null
    }

    fun clearUnregisteredBarcode() {
        _unregisteredScannedBarcode.value = null
    }

    fun onBarcodeScanned(rawCode: String): Boolean {
        val code = rawCode.trim()
        if (code.isEmpty()) return false
        val plants = (plantsState.value as? UiState.Success)?.data?.map { it.plant }.orEmpty()
        val match = plants.firstOrNull { it.barcode.equals(code, ignoreCase = true) }
        return if (match != null) {
            _activeChecklistPlant.value = match
            true
        } else {
            _unregisteredScannedBarcode.value = code
            false
        }
    }

    fun submitChecklist(
        plant: Plant,
        completedTasks: List<String>,
        conditionStatus: ConditionStatus,
        notes: String?
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.submitPlantChecklist(
                plant = plant,
                employeeName = displayName,
                completedTasks = completedTasks,
                conditionStatus = conditionStatus,
                notes = notes
            )
            _isMutating.value = false
            result.onSuccess { outcome ->
                _activeChecklistPlant.value = null
                _events.tryEmit(outcome.message)
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Gagal menyimpan ceklist.")
            }
        }
    }

    fun createPlant(
        barcode: String,
        name: String,
        species: String,
        zone: String,
        careIntervalHours: Long,
        checklistTemplates: List<String>,
        assignedUserId: String = uid,
        assignedUserName: String = displayName,
        notes: String? = null
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.createPlant(
                barcode = barcode,
                name = name,
                species = species,
                zone = zone,
                careIntervalHours = careIntervalHours,
                checklistTemplates = checklistTemplates,
                assignedUserId = assignedUserId.ifBlank { uid },
                assignedUserName = assignedUserName.ifBlank { displayName },
                notes = notes
            )
            _isMutating.value = false
            result.onSuccess { outcome ->
                _unregisteredScannedBarcode.value = null
                _events.tryEmit(outcome.message)
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Gagal menambahkan tanaman.")
            }
        }
    }

    fun updatePlant(
        plantId: String,
        barcode: String,
        name: String,
        species: String,
        zone: String,
        careIntervalHours: Long,
        checklistTemplates: List<String>,
        assignedUserId: String,
        assignedUserName: String,
        notes: String?
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.updatePlant(
                plantId = plantId,
                barcode = barcode,
                name = name,
                species = species,
                zone = zone,
                careIntervalHours = careIntervalHours,
                checklistTemplates = checklistTemplates,
                assignedUserId = assignedUserId,
                assignedUserName = assignedUserName,
                notes = notes
            )
            _isMutating.value = false
            result.onSuccess { outcome ->
                _events.tryEmit(outcome.message)
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Gagal memperbarui tanaman.")
            }
        }
    }

    fun deletePlant(plantId: String) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.deletePlant(plantId)
            _isMutating.value = false
            result.onSuccess { outcome ->
                _events.tryEmit(outcome.message)
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Gagal menghapus tanaman.")
            }
        }
    }

    fun seedStarterPlants() {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.seedStarterPlants(displayName)
            _isMutating.value = false
            result.onSuccess { outcome ->
                _events.tryEmit(outcome.message)
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Gagal memuat data tanaman awal.")
            }
        }
    }

    fun checkOverdueNotificationsNow() {
        val plants = (plantsState.value as? UiState.Success)?.data?.map { it.plant }.orEmpty()
        val overdueCount = notificationScheduler.triggerImmediateCheck(plants)
        if (overdueCount > 0) {
            _events.tryEmit("Notifikasi dikirim: $overdueCount tanaman melewati jadwal perawatan.")
        } else {
            _events.tryEmit("Semua jadwal tanaman masih aman tepat waktu.")
        }
    }

    fun currentUserUid(): String = uid
    fun currentUserName(): String = displayName

    private fun computeAnalytics(
        plants: List<Plant>,
        logs: List<com.example.data.model.CheckLog>,
        employees: List<UserProfile>,
        nowMs: Long
    ): AnalyticsSummary {
        val dayKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val shortDayFmt = SimpleDateFormat("dd/MM", Locale.US)
        val todayKey = dayKeyFmt.format(Date(nowMs))

        val todayLogs = logs.filter { it.dayKey == todayKey }
        val todayChecks = todayLogs.size
        val todayOnTime = todayLogs.count { !it.wasOverdue }
        val todayOnTimePercent = if (todayChecks == 0) 100 else ((todayOnTime * 100f) / todayChecks).toInt()

        var overdueCount = 0
        var dueSoonCount = 0
        var healthyCount = 0
        plants.forEach { plant ->
            when (plant.effectiveStatus(nowMs)) {
                PlantStatus.OVERDUE -> overdueCount++
                PlantStatus.NEEDS_CARE -> dueSoonCount++
                PlantStatus.HEALTHY -> healthyCount++
            }
        }

        val avgCompletion = if (todayLogs.isEmpty()) {
            100
        } else {
            val sumPct = todayLogs.sumOf { log ->
                if (log.totalTasksCount <= 0L) 100L
                else (log.completedTasksCount * 100L) / log.totalTasksCount
            }
            (sumPct / todayLogs.size).toInt().coerceIn(0, 100)
        }

        val last7Days = buildList {
            val cal = Calendar.getInstance()
            cal.timeInMillis = nowMs
            for (offset in 6 downTo 0) {
                val dayCal = cal.clone() as Calendar
                dayCal.add(Calendar.DAY_OF_YEAR, -offset)
                val date = dayCal.time
                val key = dayKeyFmt.format(date)
                val dayLogs = logs.filter { it.dayKey == key }
                add(
                    DailyProductivityStat(
                        dayKey = key,
                        shortLabel = shortDayFmt.format(date),
                        onTimeCount = dayLogs.count { !it.wasOverdue },
                        overdueCount = dayLogs.count { it.wasOverdue }
                    )
                )
            }
        }

        val logsByEmployee = logs.groupBy { it.employeeId }
        val employeeIds = (employees.map { it.userId } + logsByEmployee.keys).distinct()
        val employeeStats = employeeIds.map { empId ->
            val profile = employees.firstOrNull { it.userId == empId }
            val empLogs = logsByEmployee[empId].orEmpty()
            val total = maxOf(profile?.totalChecks?.toInt() ?: 0, empLogs.size)
            val onTime = if (empLogs.isNotEmpty()) empLogs.count { !it.wasOverdue } else (profile?.onTimeChecks?.toInt() ?: 0)
            val overdue = if (empLogs.isNotEmpty()) empLogs.count { it.wasOverdue } else (profile?.overdueChecks?.toInt() ?: 0)
            EmployeePerformanceStat(
                userId = empId,
                displayName = profile?.displayName?.ifBlank { null }
                    ?: empLogs.firstOrNull()?.employeeName
                    ?: "Petugas",
                zone = profile?.zone ?: "Semua Zona",
                role = profile?.role ?: "staff",
                totalChecks = total,
                onTimeChecks = onTime,
                overdueChecks = overdue,
                todayChecks = empLogs.count { it.dayKey == todayKey }
            )
        }.sortedByDescending { it.todayChecks * 100 + it.totalChecks }

        val zoneStats = plants.groupBy { it.zone.ifBlank { "Umum" } }.map { (zone, zonePlants) ->
            ZoneStat(
                zone = zone,
                plantCount = zonePlants.size,
                overdueCount = zonePlants.count { it.effectiveStatus(nowMs) == PlantStatus.OVERDUE },
                todayChecks = todayLogs.count { it.plantZone == zone }
            )
        }.sortedByDescending { it.overdueCount * 10 + it.plantCount }

        return AnalyticsSummary(
            todayChecks = todayChecks,
            todayOnTimePercent = todayOnTimePercent,
            overduePlantsCount = overdueCount,
            dueSoonPlantsCount = dueSoonCount,
            healthyPlantsCount = healthyCount,
            averageTaskCompletionPercent = avgCompletion,
            last7Days = last7Days,
            employeeStats = employeeStats,
            zoneStats = zoneStats
        )
    }

    private companion object {
        const val TAG = "FloraViewModel"
    }
}
