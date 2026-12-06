package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CargoVehicle
import com.example.data.model.CustomerNotification
import com.example.data.model.DeliveryOrder
import com.example.data.model.DeliveryStatus
import com.example.data.model.InventoryItem
import com.example.data.model.LogisticsSettings
import com.example.data.model.NotificationChannelType
import com.example.data.model.UiState
import com.example.data.model.VehicleStatus
import com.example.data.repository.LogisticsRepository
import com.example.service.LocationTracker
import com.example.service.NotificationHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiEvent {
    data class ShowMessage(val text: String) : UiEvent
}

class LogisticsViewModel(
    private val repository: LogisticsRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _selectedVehicleId = MutableStateFlow<String?>(null)
    val selectedVehicleId: StateFlow<String?> = _selectedVehicleId.asStateFlow()

    private val _liveGpsVehicleId = MutableStateFlow<String?>(null)
    val liveGpsVehicleId: StateFlow<String?> = _liveGpsVehicleId.asStateFlow()

    private var gpsJob: Job? = null

    val vehiclesState: StateFlow<UiState<List<CargoVehicle>>> =
        repository.observeVehicles(currentUserId)
            .map<List<CargoVehicle>, UiState<List<CargoVehicle>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing vehicles", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "No se pudo cargar la flota"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val deliveriesState: StateFlow<UiState<List<DeliveryOrder>>> =
        repository.observeDeliveries(currentUserId)
            .map<List<DeliveryOrder>, UiState<List<DeliveryOrder>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing deliveries", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "No se pudieron cargar las entregas"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val inventoryState: StateFlow<UiState<List<InventoryItem>>> =
        repository.observeInventory(currentUserId)
            .map<List<InventoryItem>, UiState<List<InventoryItem>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing inventory", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "No se pudo cargar el inventario"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val notificationsState: StateFlow<UiState<List<CustomerNotification>>> =
        repository.observeNotifications(currentUserId)
            .map<List<CustomerNotification>, UiState<List<CustomerNotification>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing notifications", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "No se pudieron cargar las notificaciones"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val settingsState: StateFlow<LogisticsSettings> =
        repository.observeSettings(currentUserId)
            .map { it ?: LogisticsSettings(userId = currentUserId) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(LogisticsSettings(userId = currentUserId))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = LogisticsSettings(userId = currentUserId)
            )

    fun selectVehicle(vehicleId: String?) {
        _selectedVehicleId.value = vehicleId
    }

    fun seedStarterOperations() {
        viewModelScope.launch {
            repository.seedStarterOperationsData()
                .onSuccess {
                    _events.tryEmit(UiEvent.ShowMessage("Flota, entregas e inventario inicial cargados"))
                }
                .onFailure {
                    _events.tryEmit(UiEvent.ShowMessage("Error al cargar datos iniciales: ${it.localizedMessage}"))
                }
        }
    }

    fun saveVehicle(vehicle: CargoVehicle, isEdit: Boolean) {
        viewModelScope.launch {
            val result = if (isEdit) repository.updateVehicleDetails(vehicle) else repository.createVehicle(vehicle)
            result.onSuccess {
                _events.tryEmit(UiEvent.ShowMessage(if (isEdit) "Unidad ${vehicle.code} actualizada" else "Unidad ${vehicle.code} registrada"))
            }.onFailure {
                _events.tryEmit(UiEvent.ShowMessage("Error al guardar unidad: ${it.localizedMessage}"))
            }
        }
    }

    fun advanceVehicleCheckpoint(vehicle: CargoVehicle) {
        viewModelScope.launch {
            val nextProgress = (vehicle.routeProgress + 0.15).coerceAtMost(1.0)
            val nextStatus = if (nextProgress >= 1.0) VehicleStatus.DISPONIBLE else VehicleStatus.EN_RUTA
            val nextSpeed = if (nextStatus == VehicleStatus.DISPONIBLE) 0.0 else 44.0
            val latStep = vehicle.latitude + 0.0024
            val lngStep = vehicle.longitude - 0.0019

            repository.updateVehicleTelemetry(
                vehicleId = vehicle.id,
                latitude = latStep,
                longitude = lngStep,
                speedKmh = nextSpeed,
                routeProgress = nextProgress,
                currentZone = if (nextProgress >= 1.0) "Ferretería Central (Retorno)" else vehicle.currentZone,
                gpsLiveActive = vehicle.gpsLiveActive,
                status = nextStatus
            ).onSuccess {
                val pct = (nextProgress * 100).toInt()
                _events.tryEmit(UiEvent.ShowMessage("${vehicle.code}: avance de ruta al $pct%"))
            }.onFailure {
                _events.tryEmit(UiEvent.ShowMessage("No se pudo actualizar telemetría"))
            }
        }
    }

    fun toggleLiveGpsForVehicle(context: Context, vehicle: CargoVehicle) {
        val currentlyActive = _liveGpsVehicleId.value == vehicle.id
        gpsJob?.cancel()
        gpsJob = null

        if (currentlyActive) {
            _liveGpsVehicleId.value = null
            viewModelScope.launch {
                repository.updateVehicleTelemetry(
                    vehicleId = vehicle.id,
                    latitude = vehicle.latitude,
                    longitude = vehicle.longitude,
                    speedKmh = 0.0,
                    routeProgress = vehicle.routeProgress,
                    currentZone = vehicle.currentZone,
                    gpsLiveActive = false,
                    status = vehicle.parsedStatus
                )
                _events.tryEmit(UiEvent.ShowMessage("GPS en vivo detenido para ${vehicle.code}"))
            }
            return
        }

        val tracker = LocationTracker(context.applicationContext)
        if (!tracker.hasLocationPermission()) {
            _events.tryEmit(UiEvent.ShowMessage("Activa el permiso de ubicación para transmitir GPS real"))
            return
        }

        _liveGpsVehicleId.value = vehicle.id
        _events.tryEmit(UiEvent.ShowMessage("Transmitiendo GPS en vivo para ${vehicle.code}"))

        gpsJob = viewModelScope.launch {
            tracker.locationUpdatesFlow(intervalMillis = 6000L)
                .catch { error ->
                    _liveGpsVehicleId.value = null
                    _events.tryEmit(UiEvent.ShowMessage(error.localizedMessage ?: "Error de GPS"))
                }
                .collect { loc ->
                    val speedKmh = (loc.speed * 3.6).toDouble().coerceIn(0.0, 150.0)
                    repository.updateVehicleTelemetry(
                        vehicleId = vehicle.id,
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        speedKmh = speedKmh,
                        routeProgress = (vehicle.routeProgress + 0.02).coerceAtMost(0.98),
                        currentZone = vehicle.currentZone,
                        gpsLiveActive = true,
                        status = VehicleStatus.EN_RUTA
                    )
                }
        }
    }

    fun deleteVehicle(vehicleId: String) {
        if (_liveGpsVehicleId.value == vehicleId) {
            gpsJob?.cancel()
            _liveGpsVehicleId.value = null
        }
        viewModelScope.launch {
            repository.deleteVehicle(vehicleId)
                .onSuccess { _events.tryEmit(UiEvent.ShowMessage("Unidad eliminada")) }
                .onFailure { _events.tryEmit(UiEvent.ShowMessage("Error al eliminar unidad")) }
        }
    }

    fun createDelivery(context: Context, order: DeliveryOrder) {
        viewModelScope.launch {
            repository.createDelivery(order)
                .onSuccess { newId ->
                    val settings = settingsState.value
                    val channel = settings.parsedChannel
                    val msg = buildAutoCustomerMessage(
                        orderCode = order.orderCode,
                        customerName = order.customerName,
                        status = order.parsedStatus,
                        vehicleCode = order.assignedVehicleCode,
                        etaMinutes = order.etaMinutes,
                        depotName = settings.depotName
                    )
                    repository.logCustomerNotification(
                        deliveryId = newId,
                        orderCode = order.orderCode,
                        customerName = order.customerName,
                        customerPhone = order.customerPhone,
                        channel = channel,
                        triggerStatus = order.parsedStatus,
                        message = msg
                    )
                    NotificationHelper.showAutomatedDispatchNotification(
                        context = context.applicationContext,
                        orderCode = order.orderCode,
                        customerName = order.customerName,
                        message = msg
                    )
                    _events.tryEmit(UiEvent.ShowMessage("Pedido ${order.orderCode} registrado y cliente notificado"))
                }
                .onFailure {
                    _events.tryEmit(UiEvent.ShowMessage("Error al crear entrega: ${it.localizedMessage}"))
                }
        }
    }

    fun updateDeliveryStatus(
        context: Context,
        order: DeliveryOrder,
        nextStatus: DeliveryStatus,
        customNotes: String = order.notes
    ) {
        viewModelScope.launch {
            val (nextEta, nextProgress) = when (nextStatus) {
                DeliveryStatus.PENDIENTE -> 60L to 0.0
                DeliveryStatus.CARGANDO -> 45L to 0.15
                DeliveryStatus.EN_RUTA -> 25L to 0.50
                DeliveryStatus.PROXIMO -> 8L to 0.85
                DeliveryStatus.ENTREGADO -> 0L to 1.0
                DeliveryStatus.INCIDENCIA -> order.etaMinutes.coerceAtLeast(20L) to order.stopProgress
            }

            repository.updateDeliveryStatus(
                deliveryId = order.id,
                status = nextStatus,
                etaMinutes = nextEta,
                stopProgress = nextProgress,
                notes = customNotes
            ).onSuccess {
                val settings = settingsState.value
                val shouldNotify = when (nextStatus) {
                    DeliveryStatus.EN_RUTA, DeliveryStatus.CARGANDO -> settings.autoNotifyDispatch
                    DeliveryStatus.PROXIMO -> settings.autoNotifyNearby
                    DeliveryStatus.ENTREGADO -> settings.autoNotifyDelivered
                    DeliveryStatus.INCIDENCIA -> true
                    DeliveryStatus.PENDIENTE -> false
                }
                if (shouldNotify) {
                    val msg = buildAutoCustomerMessage(
                        orderCode = order.orderCode,
                        customerName = order.customerName,
                        status = nextStatus,
                        vehicleCode = order.assignedVehicleCode,
                        etaMinutes = nextEta,
                        depotName = settings.depotName
                    )
                    repository.logCustomerNotification(
                        deliveryId = order.id,
                        orderCode = order.orderCode,
                        customerName = order.customerName,
                        customerPhone = order.customerPhone,
                        channel = settings.parsedChannel,
                        triggerStatus = nextStatus,
                        message = msg
                    )
                    NotificationHelper.showAutomatedDispatchNotification(
                        context = context.applicationContext,
                        orderCode = order.orderCode,
                        customerName = order.customerName,
                        message = msg
                    )
                    _events.tryEmit(UiEvent.ShowMessage("${order.orderCode} -> ${nextStatus.label} (Aviso enviado al cliente)"))
                } else {
                    _events.tryEmit(UiEvent.ShowMessage("${order.orderCode} actualizado a ${nextStatus.label}"))
                }
            }.onFailure {
                _events.tryEmit(UiEvent.ShowMessage("No se pudo actualizar entrega: ${it.localizedMessage}"))
            }
        }
    }

    fun assignVehicleToDelivery(
        context: Context,
        order: DeliveryOrder,
        vehicle: CargoVehicle
    ) {
        viewModelScope.launch {
            val nextStatus = if (order.parsedStatus == DeliveryStatus.PENDIENTE) {
                DeliveryStatus.CARGANDO
            } else {
                order.parsedStatus
            }
            repository.assignVehicleToDelivery(
                deliveryId = order.id,
                vehicle = vehicle,
                etaMinutes = 35L,
                status = nextStatus
            ).onSuccess {
                val settings = settingsState.value
                if (settings.autoNotifyDispatch) {
                    val msg = "Hola ${order.customerName}, tu pedido ${order.orderCode} fue asignado a la unidad ${vehicle.code} (${vehicle.driverName}) en ${settings.depotName}."
                    repository.logCustomerNotification(
                        deliveryId = order.id,
                        orderCode = order.orderCode,
                        customerName = order.customerName,
                        customerPhone = order.customerPhone,
                        channel = settings.parsedChannel,
                        triggerStatus = nextStatus,
                        message = msg
                    )
                    NotificationHelper.showAutomatedDispatchNotification(
                        context = context.applicationContext,
                        orderCode = order.orderCode,
                        customerName = order.customerName,
                        message = msg
                    )
                }
                _events.tryEmit(UiEvent.ShowMessage("${order.orderCode} asignado a ${vehicle.code}"))
            }.onFailure {
                _events.tryEmit(UiEvent.ShowMessage("Error al asignar unidad: ${it.localizedMessage}"))
            }
        }
    }

    fun deleteDelivery(deliveryId: String) {
        viewModelScope.launch {
            repository.deleteDelivery(deliveryId)
                .onSuccess { _events.tryEmit(UiEvent.ShowMessage("Entrega eliminada")) }
                .onFailure { _events.tryEmit(UiEvent.ShowMessage("Error al eliminar entrega")) }
        }
    }

    fun saveInventoryItem(item: InventoryItem, isEdit: Boolean) {
        viewModelScope.launch {
            val result = if (isEdit) repository.updateInventoryItem(item) else repository.createInventoryItem(item)
            result.onSuccess {
                _events.tryEmit(UiEvent.ShowMessage(if (isEdit) "Material ${item.sku} actualizado" else "Material ${item.sku} agregado"))
            }.onFailure {
                _events.tryEmit(UiEvent.ShowMessage("Error al guardar material: ${it.localizedMessage}"))
            }
        }
    }

    fun adjustStock(item: InventoryItem, delta: Long) {
        val next = (item.stock + delta).coerceAtLeast(0L)
        viewModelScope.launch {
            repository.adjustInventoryStock(item.id, next)
                .onFailure { _events.tryEmit(UiEvent.ShowMessage("No se pudo ajustar inventario")) }
        }
    }

    fun deleteInventoryItem(itemId: String) {
        viewModelScope.launch {
            repository.deleteInventoryItem(itemId)
                .onSuccess { _events.tryEmit(UiEvent.ShowMessage("Artículo eliminado del inventario")) }
                .onFailure { _events.tryEmit(UiEvent.ShowMessage("Error al eliminar artículo")) }
        }
    }

    fun saveSettings(settings: LogisticsSettings) {
        viewModelScope.launch {
            repository.saveSettings(settings)
                .onSuccess { _events.tryEmit(UiEvent.ShowMessage("Reglas de notificación guardadas")) }
                .onFailure { _events.tryEmit(UiEvent.ShowMessage("Error al guardar preferencias")) }
        }
    }

    fun sendManualTestNotification(context: Context, order: DeliveryOrder, channel: NotificationChannelType) {
        viewModelScope.launch {
            val settings = settingsState.value
            val msg = buildAutoCustomerMessage(
                orderCode = order.orderCode,
                customerName = order.customerName,
                status = order.parsedStatus,
                vehicleCode = order.assignedVehicleCode,
                etaMinutes = order.etaMinutes,
                depotName = settings.depotName
            )
            repository.logCustomerNotification(
                deliveryId = order.id,
                orderCode = order.orderCode,
                customerName = order.customerName,
                customerPhone = order.customerPhone,
                channel = channel,
                triggerStatus = order.parsedStatus,
                message = msg
            ).onSuccess {
                NotificationHelper.showAutomatedDispatchNotification(
                    context = context.applicationContext,
                    orderCode = order.orderCode,
                    customerName = order.customerName,
                    message = msg
                )
                _events.tryEmit(UiEvent.ShowMessage("Aviso enviado vía ${channel.label}"))
            }
        }
    }

    private fun buildAutoCustomerMessage(
        orderCode: String,
        customerName: String,
        status: DeliveryStatus,
        vehicleCode: String,
        etaMinutes: Long,
        depotName: String
    ): String {
        val unitText = if (vehicleCode.isNotBlank()) "unidad $vehicleCode" else "nuestra flota"
        return when (status) {
            DeliveryStatus.PENDIENTE -> "$depotName: Recibimos tu pedido $orderCode, $customerName. En preparación en almacén."
            DeliveryStatus.CARGANDO -> "$depotName: Tu pedido $orderCode se está cargando en $unitText. Salida estimada en breve."
            DeliveryStatus.EN_RUTA -> "$depotName: ¡Tu pedido $orderCode va en camino en la $unitText! Tiempo estimado: $etaMinutes min."
            DeliveryStatus.PROXIMO -> "$depotName: La $unitText está próxima a tu domicilio con el pedido $orderCode (ETA ~$etaMinutes min)."
            DeliveryStatus.ENTREGADO -> "$depotName: Pedido $orderCode entregado con éxito a $customerName. ¡Gracias por tu preferencia!"
            DeliveryStatus.INCIDENCIA -> "$depotName: Presentamos un retraso en ruta para el pedido $orderCode. Nuestro equipo te contactará."
        }
    }

    override fun onCleared() {
        super.onCleared()
        gpsJob?.cancel()
    }

    private companion object {
        const val TAG = "LogisticsVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
