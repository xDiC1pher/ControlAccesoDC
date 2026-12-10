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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datacenter.controlacceso.bluetooth.ControladorPuerta
import com.datacenter.controlacceso.data.ControlAccesoRepository
import com.datacenter.controlacceso.data.EstadoPuerta
import com.datacenter.controlacceso.data.SolicitudAcceso
import com.datacenter.controlacceso.data.Usuario
import com.datacenter.controlacceso.security.SeguridadUtils
import com.datacenter.controlacceso.ui.componentes.TecladoPinDialog
import com.datacenter.controlacceso.util.MonitorRed
import kotlinx.coroutines.launch

/* Maquina de estados estricta para el flujo del PIN */
enum class ModoPin {
    OCULTO,
    CONFIGURAR_NUEVO,
    CONFIRMAR_ACCESO
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaTecnico(
    usuario: Usuario,
    repo: ControlAccesoRepository,
    controladorPuerta: ControladorPuerta,
    onCerrarSesion: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val estaConectado by MonitorRed.observarConexionRed(context).collectAsState(initial = true)
    
    var estadoPuerta by remember { mutableStateOf(EstadoPuerta()) }
    var ultimaSolicitud by remember { mutableStateOf<SolicitudAcceso?>(null) }
    
    var modoPin by remember { mutableStateOf(ModoPin.OCULTO) }
    var mensajeErrorPin by remember { mutableStateOf<String?>(null) }

    var mostrarReautenticacion by remember { mutableStateOf(false) }
    var claveReautenticacion by remember { mutableStateOf("") }
    var cargandoReautenticacion by remember { mutableStateOf(false) }
    var mensajeErrorReautenticacion by remember { mutableStateOf<String?>(null) }

    androidx.compose.runtime.DisposableEffect(usuario.uid) {
        val listenerPuerta = repo.observarEstadoPuerta { estado ->
            estadoPuerta = estado
        }
        val listenerSolicitud = repo.observarUltimaSolicitudTecnico(usuario.uid) { solicitud ->
            ultimaSolicitud = solicitud
        }
        onDispose {
            listenerPuerta.remove()
            listenerSolicitud.remove()
        }
    }

    if (mostrarReautenticacion) {
        AlertDialog(
            onDismissRequest = {
                mostrarReautenticacion = false
                claveReautenticacion = ""
                mensajeErrorReautenticacion = null
            },
            title = { Text("Restablecer PIN de Acceso") },
            text = {
                Column {
                    Text("Ingrese la contrasena de su cuenta para continuar.")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = claveReautenticacion,
                        onValueChange = { claveReautenticacion = it },
                        label = { Text("Contrasena") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (mensajeErrorReautenticacion != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = mensajeErrorReautenticacion!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        cargandoReautenticacion = true
                        mensajeErrorReautenticacion = null
                        coroutineScope.launch {
                            val resultado = repo.reautenticarUsuario(claveReautenticacion)
                            cargandoReautenticacion = false
                            if (resultado.isSuccess) {
                                mostrarReautenticacion = false
                                claveReautenticacion = ""
                                mensajeErrorPin = null
                                modoPin = ModoPin.CONFIGURAR_NUEVO
                            } else {
                                mensajeErrorReautenticacion = resultado.exceptionOrNull()?.message ?: "Contrasena incorrecta"
                            }
                        }
                    },
                    enabled = !cargandoReautenticacion && claveReautenticacion.isNotBlank()
                ) {
                    if (cargandoReautenticacion) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Continuar")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        mostrarReautenticacion = false
                        claveReautenticacion = ""
                        mensajeErrorReautenticacion = null
                    },
                    enabled = !cargandoReautenticacion
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (modoPin != ModoPin.OCULTO) {
        val esConfiguracion = modoPin == ModoPin.CONFIGURAR_NUEVO
        
        TecladoPinDialog(
            titulo = if (esConfiguracion) "Nuevo PIN de 6 digitos" else "Ingresar PIN",
            subtitulo = if (esConfiguracion) "Defina su codigo personal de acceso" else "Confirme su identidad para solicitar acceso",
            mensajeError = mensajeErrorPin,
            onCancelar = { 
                modoPin = ModoPin.OCULTO
                mensajeErrorPin = null 
            },
            onConfirmar = { pinIngresado ->
                if (esConfiguracion) {
                    val saltNuevo = SeguridadUtils.generarSalt()
                    val hashNuevo = SeguridadUtils.generarHashSha256(pinIngresado, saltNuevo)
                    repo.actualizarPinUsuario(
                        uid = usuario.uid,
                        pinHash = hashNuevo,
                        pinSalt = saltNuevo,
                        onExito = { 
                            modoPin = ModoPin.OCULTO
                            mensajeErrorPin = null
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("PIN de 6 digitos actualizado")
                            }
                        },
                        onError = { error -> 
                            modoPin = ModoPin.OCULTO
                            mensajeErrorPin = null
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(error)
                            }
                        }
                    )
                } else {
                    val esValido = SeguridadUtils.verificarPin(pinIngresado, usuario.pinHash, usuario.pinSalt)
                    if (esValido) {
                        modoPin = ModoPin.OCULTO
                        mensajeErrorPin = null
                        coroutineScope.launch {
                            repo.crearSolicitudAcceso(usuario, estaConectado)
                            if (!estaConectado) {
                                snackbarHostState.showSnackbar("Sin conexion. Solicitud en cola: se enviara apenas se recupere la red.")
                            }
                        }
                    } else {
                        mensajeErrorPin = "PIN incorrecto. Intente nuevamente."
                    }
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(usuario.nombre, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("Tecnico Autorizado", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    }
                },
                actions = {
                    IconButton(onClick = { mostrarReautenticacion = true }) {
                        Icon(Icons.Filled.Key, contentDescription = "Restablecer PIN")
                    }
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
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp
            ) {
                OutlinedButton(
                    onClick = {
                        coroutineScope.launch {
                            controladorPuerta.enviarComandoLockdown(context)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text("Activar Panico (Lockdown)")
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(paddingValues)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!estaConectado) {
                Surface(
                    color = Color(0xFFF59E0B),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sin conexion a internet. Su solicitud se enviara automaticamente al recuperar la red.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Black,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (estadoPuerta.enPanico) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = if (estadoPuerta.enPanico) Icons.Filled.Warning else if (estadoPuerta.bloqueada) Icons.Filled.Lock else Icons.Filled.LockOpen,
                        contentDescription = "Estado Puerta",
                        modifier = Modifier.size(48.dp),
                        tint = if (estadoPuerta.enPanico) MaterialTheme.colorScheme.error else if (estadoPuerta.bloqueada) MaterialTheme.colorScheme.primary else Color(0xFF10B981)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (estadoPuerta.enPanico) "LOCKDOWN ACTIVO" else if (estadoPuerta.bloqueada) "PUERTA BLOQUEADA" else "PUERTA ABIERTA",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (estadoPuerta.enPanico) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (ultimaSolicitud != null) {
                Spacer(modifier = Modifier.height(16.dp))
                val colorEstado = when (ultimaSolicitud!!.estado) {
                    "PENDIENTE" -> Color(0xFFF59E0B)
                    "APROBADA" -> Color(0xFF10B981)
                    else -> MaterialTheme.colorScheme.error
                }
                val iconoEstado = when (ultimaSolicitud!!.estado) {
                    "PENDIENTE" -> Icons.Filled.Warning
                    "APROBADA" -> Icons.Filled.CheckCircle
                    else -> Icons.Filled.Block
                }
                val textoEstado = when (ultimaSolicitud!!.estado) {
                    "PENDIENTE" -> "Solicitud enviada. Esperando aprobacion del Guardia..."
                    "APROBADA" -> "Acceso aprobado por ${ultimaSolicitud!!.respondidoPor}."
                    else -> "Solicitud rechazada por ${ultimaSolicitud!!.respondidoPor}."
                }
                
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(iconoEstado, contentDescription = null, tint = colorEstado)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(ultimaSolicitud!!.estado, fontWeight = FontWeight.Bold, color = colorEstado)
                            Text(textoEstado, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            val botonDeshabilitado = estadoPuerta.enPanico
            val estaPendiente = ultimaSolicitud?.estado == "PENDIENTE"
            
            val colorBoton = when {
                estadoPuerta.enPanico -> MaterialTheme.colorScheme.error
                estaPendiente -> Color(0xFFF59E0B)
                else -> MaterialTheme.colorScheme.primary
            }

            Box(
                modifier = Modifier
                    .size(180.dp)
                    .clip(CircleShape)
                    .background(colorBoton.copy(alpha = 0.1f))
                    .border(1.dp, colorBoton.copy(alpha = 0.3f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(150.dp)
                        .clip(CircleShape)
                        .background(colorBoton.copy(alpha = 0.2f))
                        .border(1.dp, colorBoton.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .clip(CircleShape)
                            .background(colorBoton)
                            .clickable(enabled = !botonDeshabilitado && !estaPendiente) {
                                if (usuario.pinHash.isBlank()) {
                                    modoPin = ModoPin.CONFIGURAR_NUEVO
                                } else {
                                    mensajeErrorPin = null
                                    modoPin = ModoPin.CONFIRMAR_ACCESO
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (estaPendiente) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(32.dp),
                                    strokeWidth = 3.dp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                val textoL1 = if (!estaConectado) "EN COLA" else "ESPERANDO"
                                val textoL2 = if (!estaConectado) "(SIN RED)" else "GUARDIA"
                                Text(textoL1, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(textoL2, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            } else {
                                Icon(
                                    imageVector = if (estadoPuerta.enPanico) Icons.Filled.Warning else Icons.Filled.Wifi,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (estadoPuerta.enPanico) "LOCKDOWN" else "PEDIR ACCESO",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}