package com.m327.plus

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Bg = Color(0xFF080914)
private val Panel = Color(0xFF15172A)
private val Purple = Color(0xFF8B5CF6)
private val Cyan = Color(0xFF22D3EE)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            M327PlusHome()
        }
    }
}

@Composable
fun M327PlusHome() {
    var selected by remember { mutableStateOf("INICIO") }

    val tabs = listOf(
        "INICIO",
        "TV EN VIVO",
        "PELÍCULAS",
        "SERIES",
        "DEPORTES",
        "MI LISTA",
        "DESCARGAS",
        "M327 AI",
        "AJUSTES"
    )

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Bg,
            surface = Panel,
            primary = Purple,
            secondary = Cyan
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Bg
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {

                // ENCABEZADO
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "M327",
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black
                    )

                    Text(
                        " PLUS",
                        color = Purple,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black
                    )

                    Spacer(Modifier.weight(1f))

                    Icon(
                        Icons.Default.Search,
                        contentDescription = "Buscar",
                        tint = Color.LightGray
                    )

                    Spacer(Modifier.width(18.dp))

                    Icon(
                        Icons.Default.NotificationsNone,
                        contentDescription = "Notificaciones",
                        tint = Color.LightGray
                    )

                    Spacer(Modifier.width(18.dp))

                    Icon(
                        Icons.Default.AccountCircle,
                        contentDescription = "Perfil",
                        tint = Color.LightGray,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))

                // CARRUSEL PRINCIPAL
                HeroBanner()

                Spacer(Modifier.height(12.dp))

                // MENÚ HORIZONTAL
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    tabs.forEach { tab ->
                        val active = selected == tab

                        TextButton(
                            onClick = { selected = tab },
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (active)
                                        Purple.copy(alpha = 0.22f)
                                    else Panel
                                )
                                .border(
                                    1.dp,
                                    if (active) Purple else Panel,
                                    RoundedCornerShape(12.dp)
                                )
                                .focusable()
                        ) {
                            Text(
                                tab,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // CANALES MÁS VISTOS
                ContentRow(
                    "📺 CANALES MÁS VISTOS",
                    listOf(
                        "Canal 01",
                        "Canal 02",
                        "Canal 03",
                        "Canal 04",
                        "Canal 05"
                    ),
                    true
                )

                Spacer(Modifier.height(14.dp))

                // TOP 10
                ContentRow(
                    "🔥 TOP 10 PELÍCULAS",
                    (1..8).map { "Título $it" },
                    false
                )

                Spacer(Modifier.height(14.dp))

                // ESTRENOS
                ContentRow(
                    "✨ PELÍCULAS RECIÉN AGREGADAS",
                    (1..8).map { "Contenido $it" },
                    false
                )
            }
        }
    }
}

@Composable
private fun HeroBanner() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(205.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF32145F),
                        Color(0xFF111A3B),
                        Color(0xFF101322)
                    )
                )
            )
            .padding(22.dp)
    ) {
        Column(
            Modifier.align(Alignment.CenterStart)
        ) {
            Text(
                "TU ENTRETENIMIENTO",
                color = Cyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(6.dp))

            Text(
                "TODO EN UN SOLO LUGAR",
                color = Color.White,
                fontSize = 27.sp,
                fontWeight = FontWeight.Black
            )

            Text(
                "Descubre películas, series y televisión en vivo.",
                color = Color.LightGray,
                fontSize = 13.sp
            )

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = {},
                colors = ButtonDefaults.buttonColors(
                    containerColor = Purple
                )
            ) {
                Icon(Icons.Default.PlayArrow, null)
                Spacer(Modifier.width(5.dp))
                Text("EXPLORAR")
            }
        }

        Icon(
            Icons.Default.AutoAwesome,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.12f),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(130.dp)
        )
    }
}

@Composable
private fun ContentRow(
    title: String,
    items: List<String>,
    square: Boolean
) {
    Column {
        Text(
            title,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(8.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(items) { item ->

                Column(
                    Modifier.width(
                        if (square) 112.dp else 126.dp
                    )
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(if (square) 78.dp else 112.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF25294A),
                                        Color(0xFF40236A)
                                    )
                                )
                            )
                            .border(
                                1.dp,
                                Color.White.copy(alpha = 0.08f),
                                RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (square) {
                            Icon(
                                Icons.Default.Tv,
                                null,
                                tint = Cyan,
                                modifier = Modifier.size(34.dp)
                            )
                        } else {
                            Icon(
                                Icons.Default.Movie,
                                null,
                                tint = Color.White.copy(alpha = 0.75f),
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(5.dp))

                    Text(
                        item,
                        color = Color.LightGray,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
