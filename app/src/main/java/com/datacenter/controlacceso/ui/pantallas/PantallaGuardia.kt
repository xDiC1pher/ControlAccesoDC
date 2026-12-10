package com.datacenter.controlacceso.ui.pantallas

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datacenter.controlacceso.bluetooth.ControladorPuerta
import com.datacenter.controlacceso.bluetooth.DispositivoBluetooth
import com.datacenter.controlacceso.data.ControlAccesoRepository
import com.datacenter.controlacceso.data.EstadoPuerta
import com.datacenter.controlacceso.data.LogAcceso
import com.datacenter.controlacceso.data.SolicitudAcceso
import com.datacenter.controlacceso.data.Usuario
import com.datacenter.controlacceso.security.SeguridadUtils
import com.datacenter.controlacceso.util.MonitorRed
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaGuardia(
    usuario: Usuario,
    repo: ControlAccesoRepository,
    controladorPuerta: ControladorPuerta,
    permisoBtOtorgado: Boolean,
    onSolicitarPermisoBt: () -> Unit,
    onCerrarSesion: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val estaConectado by MonitorRed.observarConexionRed(context).collectAsState(initial = true)

    var estadoPuerta by remember { mutableStateOf(EstadoPuerta()) }
    var solicitudesPendientes by remember { mutableStateOf<List<SolicitudAcceso>>(emptyList()) }
    var listaUsuarios by remember { mutableStateOf<List<Usuario>>(emptyList()) }
    var logsGlobales by remember { mutableStateOf<List<LogAcceso>>(emptyList()) }
    var filtroUsuarioUid by remember { mutableStateOf<String?>(null) }

    val modoSimulacion by controladorPuerta.modoSimulacion.collectAsState()
    val dispositivoSeleccionado by controladorPuerta.dispositivoSeleccionado.collectAsState()
    var listaDispositivos by remember { mutableStateOf<List<DispositivoBluetooth>>(emptyList()) }
    var menuDispositivosExpandido by remember { mutableStateOf(false) }

    DisposableEffect(usuario.uid) {
        val listenerPuerta = repo.observarEstadoPuerta { estadoPuerta = it }
        val listenerSolicitudes = repo.observarSolicitudesPendientes { solicitudesPendientes = it }
        val listenerUsuarios = repo.observarUsuarios { listaUsuarios = it }
        val listenerLogs = repo.observarLogsGlobales { logsGlobales = it }
        onDispose {
            listenerPuerta.remove()
            listenerSolicitudes.remove()
            listenerUsuarios.remove()
            listenerLogs.remove()
        }
    }

    LaunchedEffect(permisoBtOtorgado, modoSimulacion) {
        if (!modoSimulacion && permisoBtOtorgado) {
            listaDispositivos = controladorPuerta.obtenerDispositivosEmparejados(context)
            if (listaDispositivos.isNotEmpty() && dispositivoSeleccionado == null) {
                controladorPuerta.seleccionarDispositivo(listaDispositivos.first())
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(usuario.nombre, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("Guardia de Seguridad", fontSize = 12.sp, color = MaterialTheme.colorScheme.tertiary)
                    }
                },
                actions = {
                    IconButton(onClick = {
                        repo.cerrarSesion()
                        onCerrarSesion()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Salir")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!estaConectado) {
                item {
                    Surface(
                        color = Color(0xFFF59E0B),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Sin conexion a internet. Sincronizacion en la nube pausada (control Bluetooth local operativo).",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item {
                Text("Solicitudes de Acceso", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (solicitudesPendientes.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(modifier = Modifier.padding(16.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("Sin solicitudes pendientes", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                items(solicitudesPendientes) { solicitud ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF59E0B))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = Color(0xFFF59E0B))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(solicitud.nombreTecnico, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            }
                            Text(solicitud.correoTecnico, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatearFechaHora(solicitud.fechaHora), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            
                            Spacer(modifier = Modifier.height(16.dp))
                            
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        coroutineScope.launch {
                                            repo.responderSolicitudAcceso(solicitud, false, usuario)
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Text("Rechazar")
                                }
                                
                                Button(
                                    onClick = {
                                        coroutineScope.launch {
                                            val resultadoBt = controladorPuerta.enviarComandoAbrir(context)
                                            if (resultadoBt.isSuccess) {
                                                repo.responderSolicitudAcceso(solicitud, true, usuario)
                                                repo.actualizarEstadoPuerta(EstadoPuerta(bloqueada = false, ultimoEvento = "Puerta abierta para ${solicitud.nombreTecnico} (RFCOMM)"))
                                                kotlinx.coroutines.delay(ControladorPuerta.TIEMPO_APERTURA_MS)
                                                repo.actualizarEstadoPuerta(EstadoPuerta(bloqueada = true, ultimoEvento = "Autocierre completado (Fail-Secure)"))
                                            } else {
                                                snackbarHostState.showSnackbar(resultadoBt.exceptionOrNull()?.message ?: "Error al enviar comando Bluetooth")
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                                ) {
                                    Text("Aprobar y Abrir")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Bluetooth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Control Bluetooth (HC-06)", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            }
                            Switch(checked = modoSimulacion, onCheckedChange = { controladorPuerta.alternarModoSimulacion(it) })
                        }
                        Text(if (modoSimulacion) "Modo Simulación: Activado" else "Modo Real: Transmitiendo por RFCOMM", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        
                        if (!permisoBtOtorgado) {
                            Button(onClick = onSolicitarPermisoBt, modifier = Modifier.fillMaxWidth()) {
                                Text("Solicitar Permiso Bluetooth")
                            }
                        } else if (!modoSimulacion) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(onClick = { menuDispositivosExpandido = true }, modifier = Modifier.fillMaxWidth()) {
                                    Text(dispositivoSeleccionado?.nombre ?: "Seleccionar Dispositivo")
                                }
                                DropdownMenu(expanded = menuDispositivosExpandido, onDismissRequest = { menuDispositivosExpandido = false }) {
                                    listaDispositivos.forEach { device ->
                                        DropdownMenuItem(
                                            text = { Text(device.nombre) },
                                            onClick = {
                                                controladorPuerta.seleccionarDispositivo(device)
                                                menuDispositivosExpandido = false
                                            }
                                        )
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    coroutineScope.launch {
                                        val res = controladorPuerta.probarConexionPing(context)
                                        snackbarHostState.showSnackbar(res.getOrNull() ?: res.exceptionOrNull()?.message ?: "Error")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Probar Enlace (Ping)")
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = if (estadoPuerta.enPanico) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Estado Puerta: ${if (estadoPuerta.enPanico) "LOCKDOWN" else if (estadoPuerta.bloqueada) "BLOQUEADA" else "ABIERTA"}", fontWeight = FontWeight.Bold, color = if (estadoPuerta.enPanico) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(estadoPuerta.ultimoEvento, style = MaterialTheme.typography.bodySmall, color = if (estadoPuerta.enPanico) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(8.dp))
                        if (estadoPuerta.enPanico) {
                            Button(
                                onClick = {
                                    coroutineScope.launch {
                                        val res = controladorPuerta.enviarComandoDesarmar(context)
                                        if (res.isSuccess) {
                                            repo.actualizarEstadoPuerta(EstadoPuerta(bloqueada = true, enPanico = false, ultimoEvento = "Alarma desarmada por guardia"))
                                            repo.registrarLog(usuario, "Panel Guardia", "DESARMADO", "Alarma desarmada")
                                        } else {
                                            snackbarHostState.showSnackbar(res.exceptionOrNull()?.message ?: "Error")
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Desarmar Alarma")
                            }
                        } else {
                            Button(
                                onClick = {
                                    coroutineScope.launch {
                                        val res = controladorPuerta.enviarComandoLockdown(context)
                                        if (res.isSuccess) {
                                            repo.actualizarEstadoPuerta(EstadoPuerta(bloqueada = true, enPanico = true, ultimoEvento = "Lockdown activado remoto"))
                                            repo.registrarLog(usuario, "Panel Guardia", "ALERTA", "Lockdown activado")
                                        } else {
                                            snackbarHostState.showSnackbar(res.exceptionOrNull()?.message ?: "Error")
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            ) {
                                Text("Bloquear Puerta (Lockdown)")
                            }
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Control de Personal (${listaUsuarios.size})", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        }
                        listaUsuarios.forEach { item ->
                            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${item.nombre} (${item.rol})", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                                    Text(item.correo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = item.activo,
                                    enabled = item.uid != usuario.uid,
                                    onCheckedChange = { nuevoEstado ->
                                        repo.cambiarEstadoUsuario(item.uid, nuevoEstado, onError = { /* manejar error */ })
                                        val accion = if (nuevoEstado) "HABILITADO" else "REVOCADO"
                                        repo.registrarLog(usuario, "Gestion RBAC", accion, "Acceso $accion para ${item.correo}")
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Registro Global (SHA-256)", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = filtroUsuarioUid == null,
                                    onClick = { filtroUsuarioUid = null },
                                    label = { Text("Todos") }
                                )
                            }
                            items(listaUsuarios) { usr ->
                                FilterChip(
                                    selected = filtroUsuarioUid == usr.uid,
                                    onClick = { filtroUsuarioUid = usr.uid },
                                    label = { Text(usr.nombre) }
                                )
                            }
                        }

                        val logsFiltrados = if (filtroUsuarioUid == null) logsGlobales else logsGlobales.filter { it.uid == filtroUsuarioUid }

                        logsFiltrados.take(20).forEach { log ->
                            val firmaEsperada = SeguridadUtils.generarFirmaLog(log.uid, log.metodo, log.resultado, log.fechaHora)
                            val integro = firmaEsperada == log.hashIntegridad
                            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                            Text("${log.nombreUsuario} (${log.rol}) - ${log.resultado}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("${log.metodo}: ${log.detalle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${formatearFechaHora(log.fechaHora)} | SHA-256: ${if (integro) "OK" else "ALTERADO"} (${log.hashIntegridad.take(10)}...)", style = MaterialTheme.typography.bodySmall, color = if (integro) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

private fun formatearFechaHora(timestamp: Long): String {
    if (timestamp == 0L) return "--"
    return SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault()).format(Date(timestamp))
}