package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class VehicleType(val label: String) {
    CAMION_3_5T("Camión 3.5T"),
    TORTON("Tortón 14T"),
    PICKUP("Pickup Carga"),
    PLATAFORMA("Plataforma Acero");

    companion object {
        fun fromRaw(raw: String): VehicleType =
            entries.firstOrNull { it.name == raw } ?: CAMION_3_5T
    }
}

enum class VehicleStatus(val label: String) {
    EN_RUTA("En Ruta"),
    CARGANDO("Cargando"),
    DISPONIBLE("Disponible"),
    MANTENIMIENTO("Mantenimiento");

    companion object {
        fun fromRaw(raw: String): VehicleStatus =
            entries.firstOrNull { it.name == raw } ?: DISPONIBLE
    }
}

enum class DeliveryPriority(val label: String) {
    NORMAL("Normal"),
    URGENTE("Urgente"),
    OBRA("Obra / Mayorista");

    companion object {
        fun fromRaw(raw: String): DeliveryPriority =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class DeliveryStatus(val label: String, val stepIndex: Int) {
    PENDIENTE("Pendiente", 0),
    CARGANDO("Cargando", 1),
    EN_RUTA("En Ruta", 2),
    PROXIMO("Próximo a llegar", 3),
    ENTREGADO("Entregado", 4),
    INCIDENCIA("Incidencia", 2);

    companion object {
        fun fromRaw(raw: String): DeliveryStatus =
            entries.firstOrNull { it.name == raw } ?: PENDIENTE
    }
}

enum class InventoryCategory(val label: String) {
    CONSTRUCCION("Construcción"),
    HERRAMIENTAS("Herramientas"),
    PLOMERIA("Plomería"),
    ELECTRICO("Eléctrico"),
    FIJACIONES("Fijaciones"),
    ACABADOS("Acabados");

    companion object {
        fun fromRaw(raw: String): InventoryCategory =
            entries.firstOrNull { it.name == raw } ?: CONSTRUCCION
    }
}

enum class NotificationChannelType(val label: String) {
    PUSH("Notificación Push"),
    SMS("SMS Automático"),
    WHATSAPP("WhatsApp Bot");

    companion object {
        fun fromRaw(raw: String): NotificationChannelType =
            entries.firstOrNull { it.name == raw } ?: PUSH
    }
}

@Keep
@IgnoreExtraProperties
data class CargoVehicle(
    @DocumentId val id: String = "",
    val userId: String = "",
    val code: String = "",
    val plate: String = "",
    val model: String = "",
    val driverName: String = "",
    val driverPhone: String = "",
    val vehicleType: String = VehicleType.CAMION_3_5T.name,
    val status: String = VehicleStatus.DISPONIBLE.name,
    val capacityKg: Long = 3500L,
    val currentLoadKg: Long = 0L,
    val latitude: Double = 19.4326,
    val longitude: Double = -99.1332,
    val speedKmh: Double = 0.0,
    val routeProgress: Double = 0.0,
    val currentZone: String = "Ferretería Central",
    val gpsLiveActive: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: VehicleType get() = VehicleType.fromRaw(vehicleType)
    val parsedStatus: VehicleStatus get() = VehicleStatus.fromRaw(status)
    val loadRatio: Float
        get() = if (capacityKg > 0L) (currentLoadKg.toFloat() / capacityKg.toFloat()).coerceIn(0f, 1f) else 0f
}

@Keep
@IgnoreExtraProperties
data class DeliveryOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderCode: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val deliveryAddress: String = "",
    val zone: String = "",
    val itemsSummary: String = "",
    val totalWeightKg: Double = 0.0,
    val priority: String = DeliveryPriority.NORMAL.name,
    val status: String = DeliveryStatus.PENDIENTE.name,
    val assignedVehicleId: String = "",
    val assignedVehicleCode: String = "",
    val etaMinutes: Long = 30L,
    val stopProgress: Double = 0.0,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedPriority: DeliveryPriority get() = DeliveryPriority.fromRaw(priority)
    val parsedStatus: DeliveryStatus get() = DeliveryStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class InventoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sku: String = "",
    val name: String = "",
    val category: String = InventoryCategory.CONSTRUCCION.name,
    val stock: Long = 0L,
    val minStock: Long = 10L,
    val unit: String = "piezas",
    val weightKg: Double = 1.0,
    val aisleLocation: String = "Pasillo A-1",
    val unitPrice: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: InventoryCategory get() = InventoryCategory.fromRaw(category)
    val needsRestock: Boolean get() = stock <= minStock
}

@Keep
@IgnoreExtraProperties
data class CustomerNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deliveryId: String = "",
    val orderCode: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val channel: String = NotificationChannelType.PUSH.name,
    val triggerStatus: String = DeliveryStatus.EN_RUTA.name,
    val message: String = "",
    val delivered: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedChannel: NotificationChannelType get() = NotificationChannelType.fromRaw(channel)
    val parsedStatus: DeliveryStatus get() = DeliveryStatus.fromRaw(triggerStatus)
}

@Keep
@IgnoreExtraProperties
data class LogisticsSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val autoNotifyDispatch: Boolean = true,
    val autoNotifyNearby: Boolean = true,
    val autoNotifyDelivered: Boolean = true,
    val defaultChannel: String = NotificationChannelType.WHATSAPP.name,
    val depotName: String = "Ferretería Central Matriz",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedChannel: NotificationChannelType get() = NotificationChannelType.fromRaw(defaultChannel)
}
