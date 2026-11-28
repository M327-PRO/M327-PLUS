package com.m327.plus

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.m327.plus.data.*
import kotlinx.coroutines.launch
import java.util.UUID

private val AppBackground = Color(0xFF090B14)
private val AppPanel = Color(0xFF151A2B)
private val AppCyan = Color(0xFF22D3EE)
private val AppText = Color(0xFFF4F6FF)
private val AppMuted = Color(0xFF9AA4BC)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = AppBackground,
                    surface = AppPanel,
                    primary = Color(0xFF8B5CF6),
                    secondary = AppCyan,
                    onBackground = AppText,
                    onSurface = AppText
                )
            ) {
                M327PlusApp()
            }
        }
    }
}

private enum class Product(val title: String, val storageNamespace: String) {
    M327("M327", "m327"),
    M327_PRO("M327-PRO", "m327_pro")
}

@Composable
private fun M327PlusApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val profileStore = remember { ProfileStore(context) }
    var profiles by remember { mutableStateOf(profileStore.loadProfiles()) }
    var selectedProfile by remember { mutableStateOf<UserProfile?>(null) }
    var pinProfile by remember { mutableStateOf<UserProfile?>(null) }
    var selectedProduct by remember { mutableStateOf<Product?>(null) }
    var page by remember { mutableStateOf("profiles") }
    var alert by remember { mutableStateOf("") }

    Surface(Modifier.fillMaxSize(), color = AppBackground) {
        when (page) {
            "profiles" -> ProfilesPage(
                profiles = profiles,
                onCreate = { page = "create_profile" },
                onChoose = { profile ->
                    if (profile.pinHash.isNotEmpty()) {
                        pinProfile = profile
                        page = "pin"
                    } else {
                        selectedProfile = profile
                        page = "servers"
                    }
                },
                onDelete = { profile ->
                    profileStore.deleteProfile(profile.id)
                    profiles = profileStore.loadProfiles()
                }
            )
            "create_profile" -> CreateProfilePage(
                onBack = { page = "profiles" },
                onSave = { name, avatar, kids, pin ->
                    try {
                        profileStore.createProfile(name, avatar, kids, pin)
                        profiles = profileStore.loadProfiles()
                        page = "profiles"
                    } catch (e: Exception) {
                        alert = e.message ?: "No se pudo crear el perfil."
                    }
                }
            )
            "pin" -> PinPage(
                profile = pinProfile,
                onBack = { pinProfile = null; page = "profiles" },
                onSubmit = { enteredPin ->
                    val profile = pinProfile
                    if (profile != null && profileStore.verifyPin(profile, enteredPin)) {
                        selectedProfile = profile
                        pinProfile = null
                        page = "servers"
                    } else {
                        alert = "PIN incorrecto."
                    }
                }
            )
            "servers" -> ServerPage(
                profile = selectedProfile,
                onBack = { selectedProfile = null; page = "profiles" },
                onChoose = { product ->
                    selectedProduct = product
                    page = "connection"
                }
            )
            "connection" -> {
                val product = selectedProduct
                if (product != null) ConnectionPage(
                    product = product,
                    onBack = { page = "servers" },
                    onConnected = { page = "catalog" }
                )
            }
            "catalog" -> {
                val product = selectedProduct
                if (product != null) CatalogPage(
                    product = product,
                    onBack = { page = "servers" }
                )
            }
        }

        if (alert.isNotBlank()) {
            AlertDialog(
                onDismissRequest = { alert = "" },
                confirmButton = {
                    TextButton(onClick = { alert = "" }) { Text("Aceptar") }
                },
                text = { Text(alert) },
                containerColor = AppPanel
            )
        }
    }
}

@Composable
private fun PageFrame(
    title: String,
    subtitle: String,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        Modifier.fillMaxSize()
            .background(AppBackground)
            .padding(horizontal = 22.dp, vertical = 18.dp)
    ) {
        if (onBack != null) {
            TextButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("VOLVER")
            }
        }
        Text(title, color = AppText, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = AppMuted, fontSize = 13.sp)
        Spacer(Modifier.height(20.dp))
        content()
    }
}

@Composable
private fun ProfilesPage(
    profiles: List<UserProfile>,
    onCreate: () -> Unit,
    onChoose: (UserProfile) -> Unit,
    onDelete: (UserProfile) -> Unit
) {
    PageFrame("M327 PLUS", "Selecciona tu perfil") {
        if (profiles.isEmpty()) {
            Text("Todav铆a no hay perfiles. Crea el primero para comenzar.", color = AppMuted)
        }
        LazyColumn(
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(profiles, key = { it.id }) { profile ->
                Row(
                    Modifier.fillMaxWidth()
                        .background(AppPanel, RoundedCornerShape(16.dp))
                        .clickable { onChoose(profile) }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(profile.avatar, fontSize = 32.sp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(profile.name, color = AppText, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (profile.isKids) "Perfil infantil" else "Perfil est谩ndar",
                            color = AppMuted,
                            fontSize = 12.sp
                        )
                    }
                    IconButton(onClick = { onDelete(profile) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Eliminar perfil", tint = AppMuted)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Button(onClick = onCreate, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("CREAR PERFIL")
        }
    }
}

@Composable
private fun CreateProfilePage(
    onBack: () -> Unit,
    onSave: (String, String, Boolean, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var avatar by remember { mutableStateOf("馃懁") }
    var kids by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }

    PageFrame("Crear perfil", "Configura un espacio personal", onBack) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nombre del perfil") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Text("Avatar", color = AppMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("馃懁", "馃幀", "猸�", "馃", "馃惣", "馃殌").forEach { choice ->
                Text(
                    choice,
                    modifier = Modifier
                        .background(if (avatar == choice) AppPanel else AppBackground, RoundedCornerShape(12.dp))
                        .clickable { avatar = choice }
                        .padding(10.dp),
                    fontSize = 24.sp
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = kids, onCheckedChange = { kids = it })
            Text("Perfil infantil", color = AppText)
        }
        OutlinedTextField(
            value = pin,
            onValueChange = { value ->
                if (value.length <= 8 && value.all { it.isDigit() }) pin = value
            },
            label = { Text("PIN opcional (4 a 8 d铆gitos)") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = { onSave(name, avatar, kids, pin) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("GUARDAR PERFIL") }
    }
}

@Composable
private fun PinPage(
    profile: UserProfile?,
    onBack: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    PageFrame("Verificar perfil", "Introduce el PIN de ${profile?.name.orEmpty()}", onBack) {
        OutlinedTextField(
            value = pin,
            onValueChange = { value ->
                if (value.length <= 8 && value.all { it.isDigit() }) pin = value
            },
            label = { Text("PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(14.dp))
        Button(onClick = { onSubmit(pin) }, modifier = Modifier.fillMaxWidth()) {
            Text("CONTINUAR")
        }
    }
}

@Composable
private fun ServerPage(
    profile: UserProfile?,
    onBack: () -> Unit,
    onChoose: (Product) -> Unit
) {
    PageFrame("Hola, ${profile?.name.orEmpty()}", "Selecciona tu plataforma", onBack) {
        Product.values().forEach { product ->
            Column(
                Modifier.fillMaxWidth()
                    .padding(bottom = 14.dp)
                    .background(AppPanel, RoundedCornerShape(18.dp))
                    .clickable { onChoose(product) }
                    .padding(22.dp)
            ) {
                Text(product.title, color = AppText, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("Conexi贸n y credenciales independientes", color = AppMuted, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                Text("ENTRAR  鈫�", color = AppCyan, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ConnectionPage(
    product: Product,
    onBack: () -> Unit,
    onConnected: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember(product) {
        EncryptedServerStore(context, product.storageNamespace)
    }
    val api = remember { XtreamApi() }
    val scope = rememberCoroutineScope()

    var serverName by remember { mutableStateOf(product.title) }
    var url by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    PageFrame(product.title, "Configura y verifica esta conexi贸n", onBack) {
        OutlinedTextField(
            value = serverName, onValueChange = { serverName = it },
            label = { Text("Nombre de conexi贸n") }, modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = url, onValueChange = { url = it },
            label = { Text("URL del servidor") },
            placeholder = { Text("https://servidor:8080") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = username, onValueChange = { username = it },
            label = { Text("Usuario") }, modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = password, onValueChange = { password = it },
            label = { Text("Contrase帽a") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        if (error.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(error, color = Color(0xFFFF7777))
        }
        Spacer(Modifier.height(16.dp))
        Button(
            enabled = !busy && url.isNotBlank() && username.isNotBlank() && password.isNotBlank(),
            onClick = {
                scope.launch {
                    busy = true
                    error = ""
                    try {
                        val server = XtreamServer(
                            id = UUID.randomUUID().toString(),
                            name = serverName.ifBlank { product.title },
                            baseUrl = url.trim(),
                            username = username.trim(),
                            password = password
                        )
                        api.authenticate(server)
                        val existing = store.loadServers().filterNot { it.name == server.name }
                        check(store.saveServers(existing + server)) {
                            "No se pudo guardar la conexi贸n cifrada."
                        }
                        onConnected()
                    } catch (e: Exception) {
                        error = e.message ?: "No se pudo conectar al servidor."
                    } finally {
                        busy = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (busy) "COMPROBANDO..." else "COMPROBAR Y GUARDAR")
        }
    }
}

@Composable
private fun CatalogPage(
    product: Product,
    onBack: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember(product) {
        EncryptedServerStore(context, product.storageNamespace)
    }
    val api = remember { XtreamApi() }
    val scope = rememberCoroutineScope()
    var servers by remember { mutableStateOf(store.loadServers()) }
    var server by remember { mutableStateOf(servers.firstOrNull()) }
    var kind by remember { mutableStateOf(XtreamKind.LIVE) }
    var content by remember { mutableStateOf(emptyList<XtreamContent>()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var selectedItem by remember { mutableStateOf<XtreamContent?>(null) }

    LaunchedEffect(server, kind) {
        val active = server ?: return@LaunchedEffect
        loading = true
        error = ""
        try {
            content = api.getContent(active, kind)
        } catch (e: Exception) {
            content = emptyList()
            error = e.message ?: "No se pudo cargar el cat谩logo."
        } finally {
            loading = false
        }
    }

    val activeServer = server
    val itemToPlay = selectedItem
    if (activeServer != null && itemToPlay != null &&
        itemToPlay.kind != XtreamKind.SERIES
    ) {
        PlayerPage(
            title = itemToPlay.name,
            url = makeStreamUrl(activeServer, itemToPlay),
            onBack = { selectedItem = null }
        )
        return
    }

    PageFrame("${product.title} 路 Cat谩logo", "Contenido del servidor seleccionado", onBack) {
        if (servers.isEmpty()) {
            Text("No hay una conexi贸n guardada.", color = AppMuted)
            return@PageFrame
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(XtreamKind.LIVE, XtreamKind.MOVIE, XtreamKind.SERIES).forEach { tab ->
                FilterChip(
                    selected = kind == tab,
                    onClick = { kind = tab },
                    label = {
                        Text(
                            when (tab) {
                                XtreamKind.LIVE -> "TV"
                                XtreamKind.MOVIE -> "Pel铆culas"
                                XtreamKind.SERIES -> "Series"
                            }
                        )
                    }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (loading) CircularProgressIndicator()
        if (error.isNotBlank()) Text(error, color = Color(0xFFFF7777))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(content, key = { "${it.kind}_${it.id}" }) { item ->
                Row(
                    Modifier.fillMaxWidth()
                        .background(AppPanel, RoundedCornerShape(12.dp))
                        .clickable {
                            if (item.kind != XtreamKind.SERIES) selectedItem = item
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(item.name, color = AppText)
                        Text(
                            if (item.kind == XtreamKind.SERIES) "Episodios: pendiente"
                            else "Categor铆a ${item.categoryId}",
                            color = AppMuted, fontSize = 11.sp
                        )
                    }
                    if (item.kind != XtreamKind.SERIES) Text("鈻�", color = AppCyan)
                }
            }
        }
    }
}

private fun makeStreamUrl(server: XtreamServer, item: XtreamContent): String {
    val base = server.baseUrl.trim().trimEnd('/')
        .removeSuffix("/player_api.php")
    val type = if (item.kind == XtreamKind.LIVE) "live" else "movie"
    val extension = if (item.kind == XtreamKind.LIVE) "ts"
        else item.containerExtension.ifBlank { "mp4" }
    return "$base/$type/${Uri.encode(server.username)}/${Uri.encode(server.password)}/${Uri.encode(item.id)}.$extension"
}

@Composable
private fun PlayerPage(title: String, url: String, onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        TextButton(onClick = onBack) {
            Icon(Icons.Default.ArrowBack, contentDescription = null)
            Text("  $title")
        }
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply { this.player = player }
            },
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
    }
}
