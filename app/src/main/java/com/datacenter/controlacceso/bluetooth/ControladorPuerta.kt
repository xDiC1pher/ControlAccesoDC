package com.datacenter.controlacceso.bluetooth

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

/* Entidad que representa un nodo Bluetooth emparejado */
data class DispositivoBluetooth(
    val nombre: String,
    val direccionMac: String
)

/* Controlador desacoplado de la puerta IoT con soporte para comunicacion RFCOMM real y simulacion */
class ControladorPuerta {

    companion object {
        const val TIEMPO_APERTURA_MS = 5000L
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }

    private val _modoSimulacion = MutableStateFlow(true)
    val modoSimulacion: StateFlow<Boolean> = _modoSimulacion

    private val _dispositivoSeleccionado = MutableStateFlow<DispositivoBluetooth?>(null)
    val dispositivoSeleccionado: StateFlow<DispositivoBluetooth?> = _dispositivoSeleccionado

    /* Alterna el modo de operacion entre simulado y fisico */
    fun alternarModoSimulacion(activo: Boolean) {
        _modoSimulacion.value = activo
    }

    /* Asigna el dispositivo destino para la conexion Bluetooth */
    fun seleccionarDispositivo(dispositivo: DispositivoBluetooth?) {
        _dispositivoSeleccionado.value = dispositivo
    }

    /* Verifica si la aplicacion tiene los permisos requeridos para Bluetooth */
    fun tienePermisoBluetooth(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    /* Obtiene dispositivos emparejados priorizando modulos HC-06 o DC-PUERTA */
    fun obtenerDispositivosEmparejados(context: Context): List<DispositivoBluetooth> {
        if (!tienePermisoBluetooth(context)) return emptyList()
        val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager
        val adapter = bluetoothManager?.adapter ?: return emptyList()
        if (!adapter.isEnabled) return emptyList()

        return try {
            val emparejados = adapter.bondedDevices ?: emptySet()
            emparejados.map {
                DispositivoBluetooth(it.name ?: "Desconocido", it.address)
            }.sortedByDescending {
                it.nombre.contains("HC-06", ignoreCase = true) || it.nombre.contains("DC-PUERTA", ignoreCase = true)
            }
        } catch (e: SecurityException) {
            emptyList()
        }
    }

    /* Envia un comando por RFCOMM al dispositivo de forma segura usando IO Dispatcher */
    private suspend fun enviarComandoBluetoothReal(context: Context, direccionMac: String, comando: Char): Result<String> = withContext(Dispatchers.IO) {
        if (!tienePermisoBluetooth(context)) {
            return@withContext Result.failure(SecurityException("Permiso de Bluetooth no concedido."))
        }

        val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager
        val adapter = bluetoothManager?.adapter
            ?: return@withContext Result.failure(Exception("Bluetooth no disponible en este dispositivo."))

        if (!adapter.isEnabled) {
            return@withContext Result.failure(Exception("El Bluetooth esta apagado."))
        }

        var socket: android.bluetooth.BluetoothSocket? = null
        try {
            val device = adapter.getRemoteDevice(direccionMac)
            socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.connect()
            socket.outputStream.write(comando.code)
            socket.outputStream.flush()
            delay(150)
            Result.success("Comando '$comando' enviado exitosamente.")
        } catch (e: SecurityException) {
            Result.failure(Exception("Error de seguridad: ${e.localizedMessage}"))
        } catch (e: IOException) {
            Result.failure(Exception("Error de conexion fisica con el modulo. Revise si esta encendido y en rango."))
        } catch (e: Exception) {
            Result.failure(Exception("Error inesperado al enviar comando: ${e.localizedMessage}"))
        } finally {
            try {
                socket?.close()
            } catch (e: IOException) {
                /* Ignoramos errores durante el cierre del socket */
            }
        }
    }

    /* Envia comando de apertura */
    suspend fun enviarComandoAbrir(context: Context): Result<String> {
        if (_modoSimulacion.value) {
            delay(500)
            return Result.success("Simulacion: Apertura enviada. Autocierre Fail-Secure en ${TIEMPO_APERTURA_MS / 1000}s.")
        }
        val mac = _dispositivoSeleccionado.value?.direccionMac
            ?: return Result.failure(Exception("No hay dispositivo Bluetooth seleccionado."))
        return enviarComandoBluetoothReal(context, mac, 'A')
    }

    /* Envia comando de bloqueo total de emergencia */
    suspend fun enviarComandoLockdown(context: Context): Result<String> {
        if (_modoSimulacion.value) {
            delay(200)
            return Result.success("Simulacion: Lockdown de emergencia activado.")
        }
        val mac = _dispositivoSeleccionado.value?.direccionMac
            ?: return Result.failure(Exception("No hay dispositivo Bluetooth seleccionado."))
        return enviarComandoBluetoothReal(context, mac, 'L')
    }

    /* Envia comando para desarmar el estado de panico */
    suspend fun enviarComandoDesarmar(context: Context): Result<String> {
        if (_modoSimulacion.value) {
            delay(200)
            return Result.success("Simulacion: Panico desarmado. Puerta reposa cerrada.")
        }
        val mac = _dispositivoSeleccionado.value?.direccionMac
            ?: return Result.failure(Exception("No hay dispositivo Bluetooth seleccionado."))
        return enviarComandoBluetoothReal(context, mac, 'D')
    }

    /* Envia un paquete de prueba de conexion (Ping) */
    suspend fun probarConexionPing(context: Context): Result<String> {
        if (_modoSimulacion.value) {
            delay(150)
            return Result.success("Simulacion: Enlace PING verificado correctamente.")
        }
        val mac = _dispositivoSeleccionado.value?.direccionMac
            ?: return Result.failure(Exception("No hay dispositivo Bluetooth seleccionado."))
        return enviarComandoBluetoothReal(context, mac, 'P')
    }

}