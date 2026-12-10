package com.datacenter.controlacceso.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/* Componente Modal que renderiza un teclado numerico 3x4 seguro (evitando teclado del sistema) */
@Composable
fun TecladoPinDialog(
    titulo: String,
    subtitulo: String,
    mensajeError: String? = null,
    onCancelar: () -> Unit,
    onConfirmar: (String) -> Unit,
    onRestablecer: (() -> Unit)? = null
) {
    var pinActual by remember { mutableStateOf("") }
    val maxLongitud = 6

    val onTeclaPulsada: (String) -> Unit = { tecla ->
        if (pinActual.length < maxLongitud) {
            pinActual += tecla
        }
    }

    val onBorrar: () -> Unit = {
        if (pinActual.isNotEmpty()) {
            pinActual = pinActual.dropLast(1)
        }
    }

    val onLimpiar: () -> Unit = {
        pinActual = ""
    }

    Dialog(onDismissRequest = onCancelar) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Seguridad",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    text = titulo,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Text(
                    text = subtitulo,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                /* Indicador de 6 circulos */
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val colorIndicador = if (mensajeError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    
                    for (i in 0 until maxLongitud) {
                        val estaLleno = i < pinActual.length
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .border(2.dp, colorIndicador, CircleShape)
                                .background(if (estaLleno) colorIndicador else Color.Transparent)
                        )
                    }
                }

                if (mensajeError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = mensajeError,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                /* Cuadricula del Teclado */
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        BotonTeclado("1", Modifier.weight(1f), onClick = { onTeclaPulsada("1") })
                        BotonTeclado("2", Modifier.weight(1f), onClick = { onTeclaPulsada("2") })
                        BotonTeclado("3", Modifier.weight(1f), onClick = { onTeclaPulsada("3") })
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        BotonTeclado("4", Modifier.weight(1f), onClick = { onTeclaPulsada("4") })
                        BotonTeclado("5", Modifier.weight(1f), onClick = { onTeclaPulsada("5") })
                        BotonTeclado("6", Modifier.weight(1f), onClick = { onTeclaPulsada("6") })
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        BotonTeclado("7", Modifier.weight(1f), onClick = { onTeclaPulsada("7") })
                        BotonTeclado("8", Modifier.weight(1f), onClick = { onTeclaPulsada("8") })
                        BotonTeclado("9", Modifier.weight(1f), onClick = { onTeclaPulsada("9") })
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        BotonTecladoLetra("C", Modifier.weight(1f), onClick = onLimpiar)
                        BotonTeclado("0", Modifier.weight(1f), onClick = { onTeclaPulsada("0") })
                        BotonIcono(Modifier.weight(1f), onClick = onBorrar)
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                /* Botones de Accion Inferiores */
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onRestablecer != null) {
                        TextButton(onClick = onRestablecer) {
                            Text(text = "Restablecer PIN", color = MaterialTheme.colorScheme.primary)
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    
                    Row(horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onCancelar) {
                            Text(text = "Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(
                            onClick = { onConfirmar(pinActual) },
                            enabled = pinActual.length == maxLongitud,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("Confirmar")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BotonTeclado(
    numero: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onClick() }
    ) {
        Text(
            text = numero,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun BotonTecladoLetra(
    letra: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(Color.Transparent)
            .clickable { onClick() }
    ) {
        Text(
            text = letra,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun BotonIcono(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(Color.Transparent)
            .clickable { onClick() }
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Backspace,
            contentDescription = "Borrar",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(28.dp)
        )
    }
}