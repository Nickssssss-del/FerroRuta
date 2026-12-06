package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CargoVehicle
import com.example.data.model.CustomerNotification
import com.example.data.model.DeliveryOrder
import com.example.data.model.DeliveryPriority
import com.example.data.model.DeliveryStatus
import com.example.data.model.InventoryCategory
import com.example.data.model.InventoryItem
import com.example.data.model.LogisticsSettings
import com.example.data.model.NotificationChannelType
import com.example.data.model.VehicleStatus
import com.example.data.model.VehicleType
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class LogisticsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google para operar FerroRuta.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> observeSubcollection(
        userId: String,
        collectionName: String,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesión de usuario modificada; consulta cancelada." }
        val path = "users/$uid/$collectionName"
        emitAll(
            userDoc(uid).collection(collectionName)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    fun observeVehicles(userId: String): Flow<List<CargoVehicle>> =
        observeSubcollection(userId, "vehicles", CargoVehicle::class.java)
            .map { list -> list.sortedBy { it.code } }

    fun observeDeliveries(userId: String): Flow<List<DeliveryOrder>> =
        observeSubcollection(userId, "deliveries", DeliveryOrder::class.java)
            .map { list -> list.sortedByDescending { it.createdAt?.seconds ?: 0L } }

    fun observeInventory(userId: String): Flow<List<InventoryItem>> =
        observeSubcollection(userId, "inventory", InventoryItem::class.java)
            .map { list -> list.sortedBy { it.name } }

    fun observeNotifications(userId: String): Flow<List<CustomerNotification>> =
        observeSubcollection(userId, "notifications", CustomerNotification::class.java)
            .map { list -> list.sortedByDescending { it.createdAt?.seconds ?: 0L } }

    fun observeSettings(userId: String): Flow<LogisticsSettings?> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/settings/preferences"
        emitAll(
            userDoc(uid).collection("settings").document("preferences")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            LogisticsSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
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

    suspend fun createVehicle(vehicle: CargoVehicle): Result<Unit> {
        var docPath = "users/unauthenticated/vehicles"
        return try {
            val uid = requireUserId()
            val code = vehicle.code.trim().take(20)
            val plate = vehicle.plate.trim().take(20)
            val model = vehicle.model.trim().take(60)
            val driverName = vehicle.driverName.trim().take(60)
            require(code.isNotEmpty()) { "El código de unidad es obligatorio." }
            require(plate.length >= 2) { "La placa debe tener al menos 2 caracteres." }
            require(model.length >= 2) { "El modelo debe tener al menos 2 caracteres." }
            require(driverName.length >= 2) { "El nombre del operador debe tener al menos 2 caracteres." }

            val docRef = userDoc(uid).collection("vehicles").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "code" to code,
                "plate" to plate,
                "model" to model,
                "driverName" to driverName,
                "driverPhone" to vehicle.driverPhone.trim().take(25),
                "vehicleType" to VehicleType.fromRaw(vehicle.vehicleType).name,
                "status" to VehicleStatus.fromRaw(vehicle.status).name,
                "capacityKg" to vehicle.capacityKg.coerceIn(100L, 50000L),
                "currentLoadKg" to vehicle.currentLoadKg.coerceIn(0L, 50000L),
                "latitude" to vehicle.latitude.coerceIn(-90.0, 90.0),
                "longitude" to vehicle.longitude.coerceIn(-180.0, 180.0),
                "speedKmh" to vehicle.speedKmh.coerceIn(0.0, 160.0),
                "routeProgress" to vehicle.routeProgress.coerceIn(0.0, 1.0),
                "currentZone" to vehicle.currentZone.trim().take(80),
                "gpsLiveActive" to vehicle.gpsLiveActive,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateVehicleDetails(vehicle: CargoVehicle): Result<Unit> {
        var docPath = "users/unauthenticated/vehicles/${vehicle.id}"
        return try {
            val uid = requireUserId()
            require(vehicle.id.isNotBlank()) { "ID de unidad inválido." }
            val docRef = userDoc(uid).collection("vehicles").document(vehicle.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "code" to vehicle.code.trim().take(20),
                    "plate" to vehicle.plate.trim().take(20),
                    "model" to vehicle.model.trim().take(60),
                    "driverName" to vehicle.driverName.trim().take(60),
                    "driverPhone" to vehicle.driverPhone.trim().take(25),
                    "vehicleType" to VehicleType.fromRaw(vehicle.vehicleType).name,
                    "status" to VehicleStatus.fromRaw(vehicle.status).name,
                    "capacityKg" to vehicle.capacityKg.coerceIn(100L, 50000L),
                    "currentLoadKg" to vehicle.currentLoadKg.coerceIn(0L, 50000L),
                    "currentZone" to vehicle.currentZone.trim().take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateVehicleTelemetry(
        vehicleId: String,
        latitude: Double,
        longitude: Double,
        speedKmh: Double,
        routeProgress: Double,
        currentZone: String,
        gpsLiveActive: Boolean,
        status: VehicleStatus
    ): Result<Unit> {
        var docPath = "users/unauthenticated/vehicles/$vehicleId"
        return try {
            val uid = requireUserId()
            require(vehicleId.isNotBlank()) { "ID de unidad inválido." }
            val docRef = userDoc(uid).collection("vehicles").document(vehicleId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "latitude" to latitude.coerceIn(-90.0, 90.0),
                    "longitude" to longitude.coerceIn(-180.0, 180.0),
                    "speedKmh" to speedKmh.coerceIn(0.0, 160.0),
                    "routeProgress" to routeProgress.coerceIn(0.0, 1.0),
                    "currentZone" to currentZone.trim().take(80),
                    "gpsLiveActive" to gpsLiveActive,
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteVehicle(vehicleId: String): Result<Unit> {
        var docPath = "users/unauthenticated/vehicles/$vehicleId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("vehicles").document(vehicleId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createDelivery(order: DeliveryOrder): Result<String> {
        var docPath = "users/unauthenticated/deliveries"
        return try {
            val uid = requireUserId()
            val orderCode = order.orderCode.trim().take(30)
            val customerName = order.customerName.trim().take(80)
            val customerPhone = order.customerPhone.trim().take(25)
            val deliveryAddress = order.deliveryAddress.trim().take(180)
            val zone = order.zone.trim().take(60)
            val itemsSummary = order.itemsSummary.trim().take(240)
            require(orderCode.length >= 2) { "El código de pedido es obligatorio." }
            require(customerName.length >= 2) { "El nombre del cliente es obligatorio." }
            require(customerPhone.length >= 3) { "El teléfono del cliente es obligatorio." }
            require(deliveryAddress.length >= 3) { "La dirección de entrega es obligatoria." }
            require(zone.isNotEmpty()) { "La zona es obligatoria." }
            require(itemsSummary.isNotEmpty()) { "Describe los materiales del pedido." }

            val docRef = userDoc(uid).collection("deliveries").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "orderCode" to orderCode,
                "customerName" to customerName,
                "customerPhone" to customerPhone,
                "deliveryAddress" to deliveryAddress,
                "zone" to zone,
                "itemsSummary" to itemsSummary,
                "totalWeightKg" to order.totalWeightKg.coerceIn(0.0, 50000.0),
                "priority" to DeliveryPriority.fromRaw(order.priority).name,
                "status" to DeliveryStatus.fromRaw(order.status).name,
                "assignedVehicleId" to order.assignedVehicleId.take(128),
                "assignedVehicleCode" to order.assignedVehicleCode.take(30),
                "etaMinutes" to order.etaMinutes.coerceIn(0L, 1440L),
                "stopProgress" to order.stopProgress.coerceIn(0.0, 1.0),
                "notes" to order.notes.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDeliveryStatus(
        deliveryId: String,
        status: DeliveryStatus,
        etaMinutes: Long,
        stopProgress: Double,
        notes: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated/deliveries/$deliveryId"
        return try {
            val uid = requireUserId()
            require(deliveryId.isNotBlank()) { "ID de entrega inválido." }
            val docRef = userDoc(uid).collection("deliveries").document(deliveryId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "etaMinutes" to etaMinutes.coerceIn(0L, 1440L),
                    "stopProgress" to stopProgress.coerceIn(0.0, 1.0),
                    "notes" to notes.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun assignVehicleToDelivery(
        deliveryId: String,
        vehicle: CargoVehicle,
        etaMinutes: Long,
        status: DeliveryStatus = DeliveryStatus.CARGANDO
    ): Result<Unit> {
        var docPath = "users/unauthenticated/deliveries/$deliveryId"
        return try {
            val uid = requireUserId()
            require(deliveryId.isNotBlank())
            val docRef = userDoc(uid).collection("deliveries").document(deliveryId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "assignedVehicleId" to vehicle.id.take(128),
                    "assignedVehicleCode" to vehicle.code.take(30),
                    "status" to status.name,
                    "etaMinutes" to etaMinutes.coerceIn(0L, 1440L),
                    "stopProgress" to if (status == DeliveryStatus.EN_RUTA) 0.35 else 0.15,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDelivery(deliveryId: String): Result<Unit> {
        var docPath = "users/unauthenticated/deliveries/$deliveryId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("deliveries").document(deliveryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createInventoryItem(item: InventoryItem): Result<Unit> {
        var docPath = "users/unauthenticated/inventory"
        return try {
            val uid = requireUserId()
            val sku = item.sku.trim().take(30)
            val name = item.name.trim().take(100)
            val unit = item.unit.trim().take(25)
            val aisle = item.aisleLocation.trim().take(40)
            require(sku.length >= 2) { "El SKU debe tener al menos 2 caracteres." }
            require(name.length >= 2) { "El nombre del producto es obligatorio." }
            require(unit.isNotEmpty()) { "La unidad es obligatoria." }
            require(aisle.isNotEmpty()) { "La ubicación en almacén es obligatoria." }

            val docRef = userDoc(uid).collection("inventory").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "sku" to sku,
                "name" to name,
                "category" to InventoryCategory.fromRaw(item.category).name,
                "stock" to item.stock.coerceIn(0L, 1000000L),
                "minStock" to item.minStock.coerceIn(0L, 100000L),
                "unit" to unit,
                "weightKg" to item.weightKg.coerceIn(0.0, 10000.0),
                "aisleLocation" to aisle,
                "unitPrice" to item.unitPrice.coerceIn(0.0, 1000000.0),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adjustInventoryStock(itemId: String, newStock: Long): Result<Unit> {
        var docPath = "users/unauthenticated/inventory/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank())
            val docRef = userDoc(uid).collection("inventory").document(itemId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "stock" to newStock.coerceIn(0L, 1000000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateInventoryItem(item: InventoryItem): Result<Unit> {
        var docPath = "users/unauthenticated/inventory/${item.id}"
        return try {
            val uid = requireUserId()
            require(item.id.isNotBlank())
            val docRef = userDoc(uid).collection("inventory").document(item.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "sku" to item.sku.trim().take(30),
                    "name" to item.name.trim().take(100),
                    "category" to InventoryCategory.fromRaw(item.category).name,
                    "stock" to item.stock.coerceIn(0L, 1000000L),
                    "minStock" to item.minStock.coerceIn(0L, 100000L),
                    "unit" to item.unit.trim().take(25),
                    "weightKg" to item.weightKg.coerceIn(0.0, 10000.0),
                    "aisleLocation" to item.aisleLocation.trim().take(40),
                    "unitPrice" to item.unitPrice.coerceIn(0.0, 1000000.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteInventoryItem(itemId: String): Result<Unit> {
        var docPath = "users/unauthenticated/inventory/$itemId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("inventory").document(itemId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun logCustomerNotification(
        deliveryId: String,
        orderCode: String,
        customerName: String,
        customerPhone: String,
        channel: NotificationChannelType,
        triggerStatus: DeliveryStatus,
        message: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated/notifications"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("notifications").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "deliveryId" to deliveryId.take(128),
                "orderCode" to orderCode.trim().take(30).ifEmpty { "PED" },
                "customerName" to customerName.trim().take(80).ifEmpty { "Cliente" },
                "customerPhone" to customerPhone.trim().take(25),
                "channel" to channel.name,
                "triggerStatus" to triggerStatus.name,
                "message" to message.trim().take(400),
                "delivered" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSettings(settings: LogisticsSettings): Result<Unit> {
        var docPath = "users/unauthenticated/settings/preferences"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("settings").document("preferences")
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "autoNotifyDispatch" to settings.autoNotifyDispatch,
                        "autoNotifyNearby" to settings.autoNotifyNearby,
                        "autoNotifyDelivered" to settings.autoNotifyDelivered,
                        "defaultChannel" to NotificationChannelType.fromRaw(settings.defaultChannel).name,
                        "depotName" to settings.depotName.trim().take(80).ifEmpty { "Ferretería Central" },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "autoNotifyDispatch" to settings.autoNotifyDispatch,
                        "autoNotifyNearby" to settings.autoNotifyNearby,
                        "autoNotifyDelivered" to settings.autoNotifyDelivered,
                        "defaultChannel" to NotificationChannelType.fromRaw(settings.defaultChannel).name,
                        "depotName" to settings.depotName.trim().take(80).ifEmpty { "Ferretería Central" },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun seedStarterOperationsData(): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val batch = db.batch()

            val v1Ref = userDoc(uid).collection("vehicles").document("veh_fr01")
            val v2Ref = userDoc(uid).collection("vehicles").document("veh_fr02")
            val v3Ref = userDoc(uid).collection("vehicles").document("veh_fr03")
            val v4Ref = userDoc(uid).collection("vehicles").document("veh_fr04")

            batch.set(v1Ref, mapOf(
                "userId" to uid, "code" to "FR-01", "plate" to "GTO-482-B", "model" to "Isuzu ELF 400",
                "driverName" to "Carlos Mendoza", "driverPhone" to "55 4120 8831",
                "vehicleType" to VehicleType.CAMION_3_5T.name, "status" to VehicleStatus.EN_RUTA.name,
                "capacityKg" to 3500L, "currentLoadKg" to 2840L,
                "latitude" to 19.4412, "longitude" to -99.1480, "speedKmh" to 48.0,
                "routeProgress" to 0.62, "currentZone" to "Corredor Norte", "gpsLiveActive" to false,
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            ))
            batch.set(v2Ref, mapOf(
                "userId" to uid, "code" to "FR-02", "plate" to "CDX-915-K", "model" to "Kenworth T370 Tortón",
                "driverName" to "Roberto Navarro", "driverPhone" to "55 3918 2204",
                "vehicleType" to VehicleType.TORTON.name, "status" to VehicleStatus.EN_RUTA.name,
                "capacityKg" to 14000L, "currentLoadKg" to 11200L,
                "latitude" to 19.4190, "longitude" to -99.1180, "speedKmh" to 36.0,
                "routeProgress" to 0.34, "currentZone" to "Parque Industrial Sur", "gpsLiveActive" to false,
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            ))
            batch.set(v3Ref, mapOf(
                "userId" to uid, "code" to "FR-03", "plate" to "MEX-304-P", "model" to "Ford F-350 Plataforma",
                "driverName" to "Luis Ortega", "driverPhone" to "55 7822 1190",
                "vehicleType" to VehicleType.PLATAFORMA.name, "status" to VehicleStatus.CARGANDO.name,
                "capacityKg" to 4200L, "currentLoadKg" to 1950L,
                "latitude" to 19.4326, "longitude" to -99.1332, "speedKmh" to 0.0,
                "routeProgress" to 0.08, "currentZone" to "Andén 2 - Matriz", "gpsLiveActive" to false,
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            ))
            batch.set(v4Ref, mapOf(
                "userId" to uid, "code" to "FR-04", "plate" to "NLX-671-A", "model" to "Toyota Hilux Carga",
                "driverName" to "Diego Morales", "driverPhone" to "55 6093 4412",
                "vehicleType" to VehicleType.PICKUP.name, "status" to VehicleStatus.DISPONIBLE.name,
                "capacityKg" to 1200L, "currentLoadKg" to 0L,
                "latitude" to 19.4326, "longitude" to -99.1332, "speedKmh" to 0.0,
                "routeProgress" to 0.0, "currentZone" to "Ferretería Central", "gpsLiveActive" to false,
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            ))

            val d1Ref = userDoc(uid).collection("deliveries").document("del_1041")
            val d2Ref = userDoc(uid).collection("deliveries").document("del_1042")
            val d3Ref = userDoc(uid).collection("deliveries").document("del_1043")
            val d4Ref = userDoc(uid).collection("deliveries").document("del_1044")

            batch.set(d1Ref, mapOf(
                "userId" to uid, "orderCode" to "ENT-1041", "customerName" to "Constructora Vértice S.A.",
                "customerPhone" to "55 8812 3301", "deliveryAddress" to "Av. Tecnológico 412, Obra Torre B",
                "zone" to "Corredor Norte", "itemsSummary" to "45 bultos Cemento Gris 50kg, 30 Varillas 3/8\"",
                "totalWeightKg" to 2580.0, "priority" to DeliveryPriority.OBRA.name,
                "status" to DeliveryStatus.PROXIMO.name, "assignedVehicleId" to "veh_fr01",
                "assignedVehicleCode" to "FR-01", "etaMinutes" to 12L, "stopProgress" to 0.82,
                "notes" to "Acceso por portón lateral de obra",
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            ))
            batch.set(d2Ref, mapOf(
                "userId" to uid, "orderCode" to "ENT-1042", "customerName" to "Instalaciones Hidráulicas León",
                "customerPhone" to "55 4490 1277", "deliveryAddress" to "Blvd. Industrial 890, Nave 4",
                "zone" to "Parque Industrial Sur", "itemsSummary" to "60 Tubos PVC 4\", 15 Llaves de Paso Bronce",
                "totalWeightKg" to 640.0, "priority" to DeliveryPriority.URGENTE.name,
                "status" to DeliveryStatus.EN_RUTA.name, "assignedVehicleId" to "veh_fr02",
                "assignedVehicleCode" to "FR-02", "etaMinutes" to 26L, "stopProgress" to 0.45,
                "notes" to "Confirmar recepción con Ing. Ramírez",
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            ))
            batch.set(d3Ref, mapOf(
                "userId" to uid, "orderCode" to "ENT-1043", "customerName" to "Remodelaciones del Centro",
                "customerPhone" to "55 2198 7750", "deliveryAddress" to "Calle Reforma 118, Col. Centro",
                "zone" to "Zona Centro", "itemsSummary" to "12 Cubetas Pintura Epóxica, 4 Taladros Percutores",
                "totalWeightKg" to 310.0, "priority" to DeliveryPriority.NORMAL.name,
                "status" to DeliveryStatus.CARGANDO.name, "assignedVehicleId" to "veh_fr03",
                "assignedVehicleCode" to "FR-03", "etaMinutes" to 45L, "stopProgress" to 0.12,
                "notes" to "Revisar sellado de cubetas antes de partir",
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            ))
            batch.set(d4Ref, mapOf(
                "userId" to uid, "orderCode" to "ENT-1044", "customerName" to "Taller Eléctrico Omega",
                "customerPhone" to "55 9034 6521", "deliveryAddress" to "Calz. Vallejo 550, Bodega 9",
                "zone" to "Zona Poniente", "itemsSummary" to "8 Rollos Cable Calibre 12 THW, 20 Cajas Interruptores",
                "totalWeightKg" to 195.0, "priority" to DeliveryPriority.NORMAL.name,
                "status" to DeliveryStatus.PENDIENTE.name, "assignedVehicleId" to "",
                "assignedVehicleCode" to "", "etaMinutes" to 60L, "stopProgress" to 0.0,
                "notes" to "Listo en pasillo E-2 para asignación",
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            ))

            val inventorySeeds = listOf(
                Triple("inv_cem01", "FER-CEM-50", "Cemento Portland Gris 50kg") to listOf(InventoryCategory.CONSTRUCCION.name, 140L, 40L, "bultos", 50.0, "Patio A-1", 235.0),
                Triple("inv_var38", "FER-ACE-38", "Varilla Corrugada 3/8\" 12m") to listOf(InventoryCategory.CONSTRUCCION.name, 22L, 35L, "piezas", 6.7, "Patio B-2", 168.0),
                Triple("inv_tal01", "FER-HER-18", "Taladro Percutor Industrial 850W") to listOf(InventoryCategory.HERRAMIENTAS.name, 16L, 8L, "piezas", 3.4, "Pasillo H-1", 2490.0),
                Triple("inv_pvc04", "FER-PLO-04", "Tubo PVC Sanitario 4\" x 6m") to listOf(InventoryCategory.PLOMERIA.name, 18L, 25L, "tramos", 8.2, "Pasillo P-3", 345.0),
                Triple("inv_cab12", "FER-ELE-12", "Cable THW Calibre 12 (100m)") to listOf(InventoryCategory.ELECTRICO.name, 34L, 12L, "cajas", 4.1, "Pasillo E-2", 1420.0),
                Triple("inv_tor01", "FER-FIJ-90", "Caja Taquetes y Pijas 1/4\" (500 pzs)") to listOf(InventoryCategory.FIJACIONES.name, 95L, 20L, "cajas", 1.8, "Pasillo F-4", 185.0),
                Triple("inv_pin01", "FER-ACA-19", "Pintura Epóxica Industrial 19L") to listOf(InventoryCategory.ACABADOS.name, 9L, 12L, "cubetas", 24.5, "Pasillo C-1", 1890.0)
            )
            inventorySeeds.forEach { (ids, props) ->
                val ref = userDoc(uid).collection("inventory").document(ids.first)
                batch.set(ref, mapOf(
                    "userId" to uid,
                    "sku" to ids.second,
                    "name" to ids.third,
                    "category" to props[0] as String,
                    "stock" to props[1] as Long,
                    "minStock" to props[2] as Long,
                    "unit" to props[3] as String,
                    "weightKg" to props[4] as Double,
                    "aisleLocation" to props[5] as String,
                    "unitPrice" to props[6] as Double,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ))
            }

            val n1Ref = userDoc(uid).collection("notifications").document("not_1041")
            batch.set(n1Ref, mapOf(
                "userId" to uid,
                "deliveryId" to "del_1041",
                "orderCode" to "ENT-1041",
                "customerName" to "Constructora Vértice S.A.",
                "customerPhone" to "55 8812 3301",
                "channel" to NotificationChannelType.WHATSAPP.name,
                "triggerStatus" to DeliveryStatus.PROXIMO.name,
                "message" to "FerroRuta: Tu pedido ENT-1041 está próximo a llegar en la unidad FR-01 (ETA 12 min).",
                "delivered" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ))

            val settingsRef = userDoc(uid).collection("settings").document("preferences")
            batch.set(settingsRef, mapOf(
                "userId" to uid,
                "autoNotifyDispatch" to true,
                "autoNotifyNearby" to true,
                "autoNotifyDelivered" to true,
                "defaultChannel" to NotificationChannelType.WHATSAPP.name,
                "depotName" to "Ferretería Central Matriz",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ))

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
