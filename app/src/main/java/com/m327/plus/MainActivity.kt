package com.m327.plus

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.m327.plus.data.*
import kotlinx.coroutines.launch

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

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val store = remember {
        EncryptedServerStore(context)
    }

    val api = remember {
        XtreamApi()
    }

    var servers by remember {
        mutableStateOf(store.loadServers())
    }

    var selectedServer by remember {
        mutableStateOf(servers.firstOrNull())
    }

    var selectedTab by remember {
        mutableStateOf("INICIO")
    }

    var categories by remember {
        mutableStateOf(emptyList<XtreamCategory>())
    }

    var content by remember {
        mutableStateOf(emptyList<XtreamContent>())
    }

    var selectedCategory by remember {
        mutableStateOf<String?>(null)
    }

    var serverName by remember { mutableStateOf("") }
    var serverUrl by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    var playerUrl by remember {
        mutableStateOf<String?>(null)
    }

    var playerTitle by remember {
        mutableStateOf("")
    }

    var currentKind by remember {
        mutableStateOf(XtreamKind.LIVE)
    }

    var accountStatus by remember {
        mutableStateOf("")
    }

    val player = remember {
        ExoPlayer.Builder(context).build()
    }

    DisposableEffect(Unit) {
        onDispose {
            player.release()
        }
    }

    fun loadCatalog(kind: XtreamKind) {

        val server = selectedServer ?: run {
            message = "Primero configura un servidor."
            selectedTab = "SERVIDORES"
            return
        }

        currentKind = kind
        loading = true
        message = "Consultando catálogo..."

        scope.launch {
            try {

                categories = api.getCategories(server, kind)

                content = api.getContent(server, kind)

                selectedCategory = null

                message = "${content.size} elementos encontrados."

            } catch (e: Exception) {

                message = e.message ?: "Error consultando servidor."

            } finally {
                loading = false
            }
        }
    }

    fun saveServer() {

        if (
            serverName.isBlank() ||
            serverUrl.isBlank() ||
            username.isBlank() ||
            password.isBlank()
        ) {
            message = "Completa todos los campos."
            return
        }

        loading = true
        message = "Verificando servidor..."

        scope.launch {

            try {

                val newServer = XtreamServer(
                    id = java.util.UUID.randomUUID().toString(),
                    name = serverName.trim(),
                    baseUrl = serverUrl.trim(),
                    username = username.trim(),
                    password = password
                )

                val account = api.authenticate(newServer)

                val updated = servers + newServer

                if (!store.saveServers(updated)) {
                    error("No se pudo guardar el servidor cifrado.")
                }

                servers = updated
                selectedServer = newServer

                accountStatus = account.status

                serverName = ""
                serverUrl = ""
                username = ""
                password = ""

                message = "Servidor conectado correctamente."

                selectedTab = "INICIO"

            } catch (e: Exception) {

                message = e.message ?: "No fue posible conectar."

            } finally {
                loading = false
            }
        }
    }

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
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Text(
                        "M327",
                        color = Color.White,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Black
                    )

                    Text(
                        " PLUS",
                        color = Purple,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Black
                    )

                    Spacer(Modifier.weight(1f))

                    Icon(
                        Icons.Default.Search,
                        contentDescription = "Buscar",
                        tint = Color.White,
                        modifier = Modifier.size(25.dp)
                    )

                    Spacer(Modifier.width(15.dp))

                    Icon(
                        Icons.Default.NotificationsNone,
                        contentDescription = "Notificaciones",
                        tint = Color.White,
                        modifier = Modifier.size(25.dp)
                    )

                    Spacer(Modifier.width(15.dp))

                    Icon(
                        Icons.Default.AccountCircle,
                        contentDescription = "Perfil",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {

                    val tabs = listOf(
                        "INICIO",
                        "TV EN VIVO",
                        "PELÍCULAS",
                        "SERIES",
                        "DEPORTES",
                        "MI LISTA",
                        "DESCARGAS",
                        "M327 AI",
                        "SERVIDORES",
                        "AJUSTES"
                    )

                    tabs.forEach { tab ->

                        val active = selectedTab == tab

                        Surface(
                            color = if (active) {
                                Purple.copy(alpha = 0.3f)
                            } else {
                                Panel
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .clickable {
                                    selectedTab = tab

                                    when (tab) {
                                        "TV EN VIVO" ->
                                            loadCatalog(XtreamKind.LIVE)

                                        "PELÍCULAS" ->
                                            loadCatalog(XtreamKind.MOVIE)

                                        "SERIES" ->
                                            loadCatalog(XtreamKind.SERIES)
                                    }
                                }
                                .border(
                                    1.dp,
                                    if (active) Purple else Panel,
                                    RoundedCornerShape(12.dp)
                                )
                        ) {

                            Text(
                                tab,
                                modifier = Modifier.padding(
                                    horizontal = 14.dp,
                                    vertical = 12.dp
                                ),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                if (message.isNotBlank()) {

                    Text(
                        message,
                        color = Cyan,
                        fontSize = 12.sp
                    )

                    Spacer(Modifier.height(8.dp))
                }

                when (selectedTab) {

                    "INICIO" -> {

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {

                            item {

                                HeroBanner(
                                    selectedServer?.name
                                        ?: "Conecta tu entretenimiento"
                                )
                            }

                            item {
                                Text(
                                    "SERVIDOR ACTIVO",
                                    color = Cyan,
                                    fontWeight = FontWeight.Bold
                                )

                                Text(
                                    selectedServer?.name
                                        ?: "Sin servidor configurado",
                                    color = Color.White
                                )
                            }

                            item {
                                ContentSection(
                                    "📺 CANALES MÁS VISTOS",
                                    content.filter {
                                        it.kind == XtreamKind.LIVE
                                    }.take(10)
                                )
                            }

                            item {
                                ContentSection(
                                    "🔥 PELÍCULAS",
                                    content.filter {
                                        it.kind == XtreamKind.MOVIE
                                    }.take(10)
                                )
                            }
                        }
                    }

                    "SERVIDORES" -> {

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {

                            item {

                                Text(
                                    "ADMINISTRAR SERVIDORES",
                                    color = Color.White,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Spacer(Modifier.height(12.dp))

                                InputField(
                                    "Nombre del servidor",
                                    serverName
                                ) { serverName = it }

                                InputField(
                                    "URL del servidor",
                                    serverUrl
                                ) { serverUrl = it }

                                InputField(
                                    "Usuario",
                                    username
                                ) { username = it }

                                InputField(
                                    "Contraseña",
                                    password,
                                    secret = true
                                ) { password = it }

                                Button(
                                    onClick = { saveServer() },
                                    enabled = !loading,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Purple
                                    )
                                ) {
                                    Text("CONECTAR Y GUARDAR")
                                }

                                Spacer(Modifier.height(20.dp))

                                Text(
                                    "SERVIDORES GUARDADOS",
                                    color = Cyan,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            items(servers) { server ->

                                Surface(
                                    color = Panel,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {

                                    Column(
                                        Modifier.padding(14.dp)
                                    ) {

                                        Text(
                                            server.name,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )

                                        Text(
                                            server.baseUrl,
                                            color = Color.LightGray,
                                            fontSize = 12.sp
                                        )

                                        Row {

                                            TextButton(
                                                onClick = {
                                                    selectedServer = server
                                                    message = "Servidor seleccionado."
                                                }
                                            ) {
                                                Text("SELECCIONAR")
                                            }

                                            TextButton(
                                                onClick = {

                                                    val updated = servers.filter {
                                                        it.id != server.id
                                                    }

                                                    if (store.saveServers(updated)) {
                                                        servers = updated

                                                        if (selectedServer?.id == server.id) {
                                                            selectedServer = updated.firstOrNull()
                                                        }

                                                        message = "Servidor eliminado."
                                                    }
                                                }
                                            ) {
                                                Text(
                                                    "ELIMINAR",
                                                    color = Color.Red
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "TV EN VIVO",
                    "PELÍCULAS",
                    "SERIES" -> {

                        Column(
                            Modifier.fillMaxSize()
                        ) {

                            Text(
                                selectedTab,
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(Modifier.height(10.dp))

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {

                                item {

                                    FilterChip(
                                        selected = selectedCategory == null,
                                        onClick = {
                                            selectedCategory = null
                                        },
                                        label = { Text("TODOS") }
                                    )
                                }

                                items(categories) { category ->

                                    FilterChip(
                                        selected = selectedCategory == category.id,
                                        onClick = {
                                            selectedCategory = category.id
                                        },
                                        label = {
                                            Text(category.name)
                                        }
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            if (loading) {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            val visibleContent = content.filter {
                                selectedCategory == null ||
                                    it.categoryId == selectedCategory
                            }

                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {

                                items(visibleContent) { item ->

                                    Surface(
                                        color = Panel,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {

                                                val server = selectedServer
                                                    ?: return@clickable

                                                if (item.kind == XtreamKind.SERIES) {
                                                    message = "Consulta de episodios pendiente."
                                                    return@clickable
                                                }

                                                val extension =
                                                    item.containerExtension
                                                        .ifBlank { "mp4" }

                                                val action = if (
                                                    item.kind == XtreamKind.LIVE
                                                ) "live" else "movie"

                                                val url =
                                                    server.baseUrl.trimEnd('/') +
                                                    "/$action/" +
                                                    Uri.encode(server.username) +
                                                    "/" +
                                                    Uri.encode(server.password) +
                                                    "/" +
                                                    item.id +
                                                    if (action == "live") ".ts"
                                                    else ".$extension"

                                                playerTitle = item.name
                                                playerUrl = url
                                            }
                                    ) {

                                        Row(
                                            Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {

                                            Icon(
                                                if (item.kind == XtreamKind.LIVE) {
                                                    Icons.Default.Tv
                                                } else {
                                                    Icons.Default.Movie
                                                },
                                                null,
                                                tint = Cyan
                                            )

                                            Spacer(Modifier.width(12.dp))

                                            Text(
                                                item.name,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "DEPORTES",
                    "MI LISTA",
                    "DESCARGAS",
                    "M327 AI",
                    "AJUSTES" -> {

                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {

                            Text(
                                selectedTab,
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold
