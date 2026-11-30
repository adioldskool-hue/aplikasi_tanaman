package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.CheckLog
import com.example.data.model.CheckLogUiItem
import com.example.data.model.ConditionStatus
import com.example.data.model.Plant
import com.example.data.model.PlantStatus
import com.example.data.model.PlantUiItem
import com.example.data.model.UserProfile
import com.example.data.model.WriteOutcome
import com.example.data.network.NetworkMonitor
import com.example.data.offline.ScheduleCacheStore
import com.example.notifications.NotificationScheduler
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FloraRepository(
    private val db: FirebaseFirestore,
    private val networkMonitor: NetworkMonitor,
    private val scheduleCacheStore: ScheduleCacheStore,
    private val notificationScheduler: NotificationScheduler,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context, networkMonitor: NetworkMonitor) : this(
        db = createConfiguredFirestore(context.applicationContext),
        networkMonitor = networkMonitor,
        scheduleCacheStore = ScheduleCacheStore(context.applicationContext),
        notificationScheduler = NotificationScheduler(context.applicationContext)
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
    }

    private fun isBootstrappedAdmin(user: FirebaseUser): Boolean {
        return user.isEmailVerified && user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
    }

    fun observeIsAdmin(uid: String): Flow<Boolean> = flow {
        val currentUser = auth.currentUser
        if (currentUser == null || uid.isBlank()) {
            emit(false)
            return@flow
        }
        if (isBootstrappedAdmin(currentUser)) {
            emit(true)
            return@flow
        }
        val docRef = db.collection("admins").document(uid)
        emitAll(
            docRef.snapshots()
                .map { it.exists() }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(false)
                }
        )
    }

    suspend fun ensureUserProfile(user: FirebaseUser, isAdmin: Boolean): Result<WriteOutcome> {
        val path = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "UID pengguna tidak sesuai." }
            val docRef = db.collection("users").document(uid)
            val displayName = (user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")
                ?: "Petugas Kebun").take(80)
            val role = if (isAdmin) "admin" else "staff"

            val existing = withTimeoutOrNull(3000L) { docRef.get().await() }
            if (existing == null || !existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "role" to role,
                    "zone" to "Semua Zona",
                    "totalChecks" to 0L,
                    "onTimeChecks" to 0L,
                    "overdueChecks" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                executeWriteOfflineSafe(
                    task = docRef.set(payload),
                    opType = OperationType.CREATE,
                    path = path,
                    onlineMsg = "Profil pengguna tersinkron.",
                    offlineMsg = "Profil dibuat secara offline."
                )
            } else {
                val updatePayload = mutableMapOf<String, Any>(
                    "displayName" to displayName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (isAdmin && existing.getString("role") != "admin") {
                    updatePayload["role"] = "admin"
                }
                executeWriteOfflineSafe(
                    task = docRef.update(updatePayload),
                    opType = OperationType.UPDATE,
                    path = path,
                    onlineMsg = "Profil diperbarui.",
                    offlineMsg = "Profil diperbarui secara offline."
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observePlants(uid: String, isAdmin: Boolean): Flow<List<PlantUiItem>> = flow {
        require(uid.isNotBlank()) { "UID tidak boleh kosong" }
        val query = if (isAdmin) {
            db.collection("plants")
        } else {
            db.collection("plants").whereEqualTo("assignedUserId", uid)
        }
        val path = "plants"
        emitAll(
            query.snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    val items = snapshot.documents.mapNotNull { doc ->
                        val plant = doc.toObject(
                            Plant::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        plant?.let {
                            PlantUiItem(
                                plant = it,
                                hasPendingSync = doc.metadata.hasPendingWrites()
                            )
                        }
                    }.sortedBy { it.plant.nextDueAtEpochMs }
                    val rawPlants = items.map { it.plant }
                    scheduleCacheStore.savePlantSchedules(rawPlants)
                    notificationScheduler.scheduleNextDueAlarm(rawPlants)
                    items
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCheckLogs(uid: String, isAdmin: Boolean): Flow<List<CheckLogUiItem>> = flow {
        require(uid.isNotBlank()) { "UID tidak boleh kosong" }
        val query = if (isAdmin) {
            db.collection("check_logs")
        } else {
            db.collection("check_logs").whereEqualTo("employeeId", uid)
        }
        val path = "check_logs"
        emitAll(
            query.snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        val log = doc.toObject(
                            CheckLog::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        log?.let {
                            CheckLogUiItem(
                                log = it,
                                hasPendingSync = doc.metadata.hasPendingWrites()
                            )
                        }
                    }.sortedByDescending { it.log.checkedAtEpochMs }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeEmployees(uid: String, isAdmin: Boolean): Flow<List<UserProfile>> = flow {
        require(uid.isNotBlank()) { "UID tidak boleh kosong" }
        if (isAdmin) {
            val path = "users"
            emitAll(
                db.collection("users").snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.totalChecks }
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val exceptionToLog = firestoreError ?: (error as? Exception)
                        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                        }
                        throw error
                    }
            )
        } else {
            val path = "users/$uid"
            emitAll(
                db.collection("users").document(uid).snapshots()
                    .map { doc ->
                        val profile = doc.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        listOfNotNull(profile)
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val exceptionToLog = firestoreError ?: (error as? Exception)
                        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                            handleFirestoreError(exceptionToLog, OperationType.GET, path)
                        }
                        throw error
                    }
            )
        }
    }

    suspend fun createPlant(
        barcode: String,
        name: String,
        species: String,
        zone: String,
        careIntervalHours: Long,
        checklistTemplates: List<String>,
        assignedUserId: String,
        assignedUserName: String,
        notes: String? = null,
        initialDueOffsetMs: Long? = null
    ): Result<WriteOutcome> {
        val docRef = db.collection("plants").document()
        val path = docRef.path
        return try {
            val uid = requireUserId()
            val cleanBarcode = barcode.trim().take(64)
            val cleanName = name.trim().take(100)
            val cleanSpecies = species.trim().take(100)
            val cleanZone = zone.trim().take(60)
            val cleanTasks = checklistTemplates.map { it.trim() }.filter { it.isNotEmpty() }.take(15)
            require(cleanBarcode.isNotEmpty()) { "Barcode wajib diisi." }
            require(cleanName.isNotEmpty()) { "Nama tanaman wajib diisi." }
            require(cleanZone.isNotEmpty()) { "Zona tanaman wajib diisi." }
            require(cleanTasks.isNotEmpty()) { "Minimal 1 item ceklist wajib diisi." }
            val boundedInterval = careIntervalHours.coerceIn(1L, 720L)
            val dueAt = System.currentTimeMillis() + (initialDueOffsetMs ?: (boundedInterval * 3_600_000L))
            val initialStatus = if (dueAt < System.currentTimeMillis()) {
                PlantStatus.OVERDUE.name
            } else {
                PlantStatus.HEALTHY.name
            }

            val payload = mapOf(
                "ownerId" to uid,
                "assignedUserId" to assignedUserId.ifBlank { uid }.take(128),
                "assignedUserName" to assignedUserName.ifBlank { "Petugas Lapangan" }.take(80),
                "barcode" to cleanBarcode,
                "name" to cleanName,
                "species" to cleanSpecies,
                "zone" to cleanZone,
                "careIntervalHours" to boundedInterval,
                "checklistTemplates" to cleanTasks,
                "nextDueAtEpochMs" to dueAt,
                "status" to initialStatus,
                "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            executeWriteOfflineSafe(
                task = docRef.set(payload),
                opType = OperationType.CREATE,
                path = path,
                onlineMsg = "Tanaman \"$cleanName\" berhasil disimpan & tersinkron.",
                offlineMsg = "Tanaman \"$cleanName\" disimpan offline. Akan otomatis sinkron saat terhubung."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePlant(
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
    ): Result<WriteOutcome> {
        val path = "plants/$plantId"
        return try {
            requireUserId()
            require(plantId.isNotBlank()) { "ID tanaman tidak valid." }
            val cleanBarcode = barcode.trim().take(64)
            val cleanName = name.trim().take(100)
            val cleanZone = zone.trim().take(60)
            val cleanTasks = checklistTemplates.map { it.trim() }.filter { it.isNotEmpty() }.take(15)
            require(cleanBarcode.isNotEmpty() && cleanName.isNotEmpty() && cleanZone.isNotEmpty() && cleanTasks.isNotEmpty()) {
                "Lengkapi seluruh kolom tanaman yang wajib."
            }
            val payload = mutableMapOf<String, Any>(
                "assignedUserId" to assignedUserId.take(128),
                "assignedUserName" to assignedUserName.take(80),
                "barcode" to cleanBarcode,
                "name" to cleanName,
                "species" to species.trim().take(100),
                "zone" to cleanZone,
                "careIntervalHours" to careIntervalHours.coerceIn(1L, 720L),
                "checklistTemplates" to cleanTasks,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            notes?.trim()?.takeIf { it.isNotEmpty() }?.take(300)?.let {
                payload["notes"] = it
            }

            executeWriteOfflineSafe(
                task = db.collection("plants").document(plantId).update(payload),
                opType = OperationType.UPDATE,
                path = path,
                onlineMsg = "Data tanaman \"$cleanName\" diperbarui.",
                offlineMsg = "Perubahan \"$cleanName\" disimpan offline & menunggu sinkronisasi."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePlant(plantId: String): Result<WriteOutcome> {
        val path = "plants/$plantId"
        return try {
            requireUserId()
            require(plantId.isNotBlank()) { "ID tanaman tidak valid." }
            executeWriteOfflineSafe(
                task = db.collection("plants").document(plantId).delete(),
                opType = OperationType.DELETE,
                path = path,
                onlineMsg = "Tanaman dihapus dari daftar pantauan.",
                offlineMsg = "Penghapusan disimpan offline & akan disinkronkan."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun submitPlantChecklist(
        plant: Plant,
        employeeName: String,
        completedTasks: List<String>,
        conditionStatus: ConditionStatus,
        notes: String?
    ): Result<WriteOutcome> {
        val logRef = db.collection("check_logs").document()
        val path = logRef.path
        return try {
            val uid = requireUserId()
            require(plant.id.isNotBlank()) { "Tanaman belum tersimpan." }
            val nowMs = System.currentTimeMillis()
            val wasOverdue = plant.nextDueAtEpochMs > 0L && nowMs > plant.nextDueAtEpochMs
            val nextDueMs = nowMs + plant.careIntervalHours.coerceIn(1L, 720L) * 3_600_000L
            val newPlantStatus = when (conditionStatus) {
                ConditionStatus.HEALTHY -> PlantStatus.HEALTHY.name
                ConditionStatus.NEEDS_ATTENTION, ConditionStatus.CRITICAL -> PlantStatus.NEEDS_CARE.name
            }
            val cleanTasks = completedTasks.map { it.trim() }.filter { it.isNotEmpty() }.take(15)
            val totalTasks = plant.checklistTemplates.size.coerceIn(1, 15).toLong()
            val completedCount = cleanTasks.size.toLong().coerceAtMost(totalTasks)
            val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))
            val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500)

            val logPayload = mapOf(
                "plantId" to plant.id,
                "plantName" to plant.name.take(100),
                "plantBarcode" to plant.barcode.take(64),
                "plantZone" to plant.zone.take(60),
                "employeeId" to uid,
                "employeeName" to employeeName.ifBlank { "Petugas" }.take(80),
                "completedTasks" to cleanTasks,
                "totalTasksCount" to totalTasks,
                "completedTasksCount" to completedCount,
                "conditionStatus" to conditionStatus.name,
                "wasOverdue" to wasOverdue,
                "notes" to cleanNotes,
                "checkedAtEpochMs" to nowMs,
                "dayKey" to dayKey,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val plantUpdate = mutableMapOf<String, Any>(
                "nextDueAtEpochMs" to nextDueMs,
                "status" to newPlantStatus,
                "lastCheckedAt" to FieldValue.serverTimestamp(),
                "lastCheckedByUid" to uid,
                "lastCheckedByName" to employeeName.ifBlank { "Petugas" }.take(80),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            cleanNotes?.take(300)?.let { plantUpdate["notes"] = it }

            val userUpdate = mutableMapOf<String, Any>(
                "totalChecks" to FieldValue.increment(1L),
                "lastActiveAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (wasOverdue) {
                userUpdate["overdueChecks"] = FieldValue.increment(1L)
            } else {
                userUpdate["onTimeChecks"] = FieldValue.increment(1L)
            }

            val batch = db.batch()
            batch.set(logRef, logPayload)
            batch.update(db.collection("plants").document(plant.id), plantUpdate)
            batch.update(db.collection("users").document(uid), userUpdate)

            executeWriteOfflineSafe(
                task = batch.commit(),
                opType = OperationType.WRITE,
                path = path,
                onlineMsg = "Ceklist \"${plant.name}\" berhasil dicatat & tersinkron!",
                offlineMsg = "Ceklist \"${plant.name}\" tersimpan offline. Sinkronisasi otomatis berjalan saat online."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun seedStarterPlants(employeeName: String): Result<WriteOutcome> {
        val path = "plants"
        return try {
            val uid = requireUserId()
            val nowMs = System.currentTimeMillis()
            val batch = db.batch()
            val samples = listOf(
                Triple("PLT-MON-001", "Monstera Deliciosa A1", "Greenhouse A · Rak 1") to (-45 * 60_000L), // Already overdue for immediate demo!
                Triple("PLT-CAL-002", "Calathea Orbifolia B2", "Greenhouse B · Lembab") to (90 * 60_000L), // Due soon
                Triple("PLT-ANG-003", "Anggrek Bulan Putih C1", "Nursery C · Meja 3") to (12 * 3_600_000L), // Healthy
                Triple("PLT-FIC-004", "Ficus Lyrata D4", "Zona D · Atap Kaca") to (20 * 3_600_000L) // Healthy
            )
            samples.forEachIndexed { idx, (meta, offsetMs) ->
                val (barcode, name, zone) = meta
                val docRef = db.collection("plants").document()
                val dueAt = nowMs + offsetMs
                val status = when {
                    offsetMs < 0L -> PlantStatus.OVERDUE.name
                    offsetMs <= 2 * 3_600_000L -> PlantStatus.NEEDS_CARE.name
                    else -> PlantStatus.HEALTHY.name
                }
                val speciesList = listOf(
                    "Monstera deliciosa",
                    "Goeppertia orbifolia",
                    "Phalaenopsis amabilis",
                    "Ficus lyrata"
                )
                val payload = mapOf(
                    "ownerId" to uid,
                    "assignedUserId" to uid,
                    "assignedUserName" to employeeName.ifBlank { "Petugas Lapangan" }.take(80),
                    "barcode" to barcode,
                    "name" to name,
                    "species" to speciesList[idx],
                    "zone" to zone,
                    "careIntervalHours" to 24L,
                    "checklistTemplates" to listOf(
                        "Cek kelembaban media tanam",
                        "Siram air sesuai takaran",
                        "Periksa hama & bercak daun",
                        "Bersihkan area pot & label"
                    ),
                    "nextDueAtEpochMs" to dueAt,
                    "status" to status,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(docRef, payload)
            }

            executeWriteOfflineSafe(
                task = batch.commit(),
                opType = OperationType.WRITE,
                path = path,
                onlineMsg = "4 tanaman awal berhasil ditambahkan ke database!",
                offlineMsg = "4 tanaman awal disimpan offline dan akan otomatis tersinkron."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun executeWriteOfflineSafe(
        task: Task<Void>,
        opType: OperationType,
        path: String,
        onlineMsg: String,
        offlineMsg: String
    ): Result<WriteOutcome> {
        task.addOnFailureListener { error ->
            handleFirestoreError(error, opType, path)
        }
        if (!networkMonitor.isOnline.value) {
            return Result.success(WriteOutcome(queuedOffline = true, message = offlineMsg))
        }
        val completed = withTimeoutOrNull(4500L) {
            task.await()
            true
        }
        return if (completed == true) {
            Result.success(WriteOutcome(queuedOffline = false, message = onlineMsg))
        } else {
            Result.success(WriteOutcome(queuedOffline = true, message = offlineMsg))
        }
    }

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "adioldskool@gmail.com"

        fun createConfiguredFirestore(context: Context): FirebaseFirestore {
            val dbId = context.getString(R.string.firestore_database_id)
            val instance = FirebaseFirestore.getInstance(dbId)
            try {
                instance.firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(
                        persistentCacheSettings {
                            setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                        }
                    )
                }
            } catch (_: IllegalStateException) {
                // Settings already frozen after first Firestore operation
            }
            return instance
        }
    }
}
