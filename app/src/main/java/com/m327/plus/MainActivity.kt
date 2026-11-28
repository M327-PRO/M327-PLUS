package com.m327.plus

import android.graphics.BitmapFactory
import android.content.pm.ActivityInfo
import android.content.Intent
import android.os.Build
import android.util.Log
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.m327.plus.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL
import java.util.UUID
import java.io.File
import java.util.Locale

private val BG = Color(0xFF080914)
private val PANEL = Color(0xFF15182B)
private val PURPLE = Color(0xFF8B35FF)
private val VIOLET = Color(0xFFB15CFF)
private val CYAN = Color(0xFF23D8F2)
private val TXT = Color(0xFFF7F5FF)
private val MUTED = Color(0xFFA9A8BC)
private val STROKE = Color(0xFF39304F)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        M327Care.install(this)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = BG, surface = PANEL, primary = PURPLE,
                    secondary = CYAN, onBackground = TXT, onSurface = TXT
                )
            ) { M327Root() }
        }
    }
}

private enum class Product(val title: String, val namespace: String) {
    M327("M327", "m327"), PRO("M327-PRO", "m327_pro")
}

private enum class Tab(val label: String) {
    HOME("Inicio"), LIVE("TV en Vivo"), MOVIES("Pel铆culas"), SERIES("Series"),
    SPORTS("M327 Sports"), KIDS("Kids"), LIST("Mi Lista"), DOWNLOADS("Descargas"),
    AI("M327 AI"), SETTINGS("Ajustes")
}

@Composable
private fun M327Root() {
    val context = LocalContext.current
    val profileStore = remember { ProfileStore(context) }
    var profiles by remember { mutableStateOf(runCatching { profileStore.loadProfiles() }.getOrDefault(emptyList())) }
    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var pinProfile by remember { mutableStateOf<UserProfile?>(null) }
    var product by remember { mutableStateOf<Product?>(null) }
    var page by remember { mutableStateOf("profiles") }
    var alert by remember { mutableStateOf("") }

    Surface(Modifier.fillMaxSize(), color = BG) {
        when (page) {
            "profiles" -> ProfilesPage(
                profiles,
                { page = "new" },
                { page = "care" },
                { selected ->
                    if (selected.pinHash.isNotEmpty()) {
                        pinProfile = selected
                        page = "pin"
                    } else {
                        profile = selected
                        page = "products"
                    }
                },
                { selected ->
                    profileStore.deleteProfile(selected.id)
                    profiles = profileStore.loadProfiles()
                }
            )
            "care" -> M327CarePage(onBack = { page = "profiles" })
            "new" -> NewProfilePage(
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
                pinProfile,
                { pinProfile = null; page = "profiles" },
                { entered ->
                    val selected = pinProfile
                    if (selected != null && profileStore.verifyPin(selected, entered)) {
                        profile = selected
                        pinProfile = null
                        page = "products"
                    } else {
                        alert = "PIN incorrecto."
                    }
                }
            )
            "products" -> ProductsPage(profile, { profile = null; page = "profiles" }) {
                product = it
                page = "connection"
            }
            "connection" -> product?.let { selected ->
                ConnectionPage(selected, { page = "products" }, { page = "home" })
            }
            "home" -> product?.let { selected ->
                HomePage(
                    profile, selected,
                    { page = "products" },
                    { profile = null; page = "profiles" },
                    { page = "connection" }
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
                containerColor = PANEL
            )
        }
    }
}

@Composable
private fun ProfilesPage(
    profiles: List<UserProfile>,
    onNew: () -> Unit,
    onCare: () -> Unit,
    onSelect: (UserProfile) -> Unit,
    onDelete: (UserProfile) -> Unit
) {
    Frame("M327 PLUS", "Selecciona tu perfil") {
        if (profiles.isEmpty()) {
            Text(
                "Crea tu primer perfil para comenzar.",
                color = MUTED,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(profiles, key = { it.id }) { p ->
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(PANEL)
                        .clickable { onSelect(p) }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(p.avatar, fontSize = 32.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name, color = TXT, fontWeight = FontWeight.Bold)
                        Text(
                            if (p.isKids) "Perfil infantil" else "Perfil est谩ndar",
                            color = MUTED,
                            fontSize = 12.sp
                        )
                    }
                    TextButton(onClick = { onDelete(p) }) { Text("Eliminar") }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        ActionButton("+  CREAR PERFIL", onClick = onNew)
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = onCare, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("M327 CARE 路 DIAGN脫STICO", color = CYAN)
        }
    }
}

@Composable
private fun NewProfilePage(
    onBack: () -> Unit,
    onSave: (String, String, Boolean, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var avatar by remember { mutableStateOf("馃懁") }
    var kids by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    val avatars = listOf("馃懁", "馃", "馃惣", "馃", "猸�", "馃幀")

    Frame("Crear perfil", "Personaliza tu experiencia", onBack) {
        // El formulario ocupa el espacio disponible y se desplaza.
        // El bot贸n queda fuera del 谩rea desplazable para permanecer visible.
        Column(Modifier.fillMaxWidth().weight(1f)) {
            Column(
                Modifier.fillMaxWidth().weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Field(name, { name = it }, "Nombre del perfil")

                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    avatars.forEach { option ->
                        Text(
                            option,
                            Modifier.clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (avatar == option) PURPLE.copy(alpha = 0.30f) else PANEL
                                )
                                .border(
                                    1.dp,
                                    if (avatar == option) VIOLET else STROKE,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { avatar = option }
                                .padding(horizontal = 15.dp, vertical = 12.dp),
                            fontSize = 25.sp
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = kids,
                        onCheckedChange = { kids = it }
                    )
                    Text("Perfil infantil", color = TXT)
                }

                Field(
                    pin,
                    { value ->
                        if (value.length <= 8 && value.all(Char::isDigit)) pin = value
                    },
                    "PIN opcional (4 a 8 d铆gitos)",
                    password = true,
                    numeric = true
                )
                if (pin.isNotEmpty() && pin.length < 4) {
                    Text("El PIN debe tener entre 4 y 8 d铆gitos.", color = MUTED, fontSize = 12.sp)
                }
            }

            Spacer(Modifier.height(10.dp))
            ActionButton(
                "GUARDAR PERFIL",
                enabled = name.isNotBlank() && (pin.isEmpty() || pin.length >= 4)
            ) {
                onSave(name.trim(), avatar, kids, pin)
            }
        }
    }
}

@Composable
private fun PinPage(
    p: UserProfile?,
    onBack: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    Frame("Verificar perfil", "Introduce el PIN de ${p?.name.orEmpty()}", onBack) {
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            Field(
                pin,
                { if (it.length <= 8 && it.all(Char::isDigit)) pin = it },
                "PIN",
                password = true,
                numeric = true
            )
            Spacer(Modifier.height(14.dp))
            ActionButton("CONTINUAR", enabled = pin.isNotEmpty()) { onSubmit(pin) }
        }
    }
}

@Composable
private fun ProductsPage(
    p: UserProfile?,
    onBack: () -> Unit,
    onChoose: (Product) -> Unit
) {
    Frame("Hola, ${p?.name.orEmpty()}", "Selecciona tu plataforma", onBack) {
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            Product.values().forEach { item ->
                Column(
                    Modifier.fillMaxWidth().padding(bottom = 12.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.horizontalGradient(listOf(Color(0xFF32105F), PANEL))
                        )
                        .clickable { onChoose(item) }
                        .padding(22.dp)
                ) {
                    Text(
                        item.title, color = TXT, fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text("Conexi贸n y cat谩logo independientes", color = MUTED)
                    Spacer(Modifier.height(8.dp))
                    Text("SELECCIONAR  鈫�", color = CYAN, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ConnectionPage(
    product: Product,
    onBack: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val store = remember(product) { EncryptedServerStore(context, product.namespace) }
    val api = remember { XtreamApi() }
    val scope = rememberCoroutineScope()
    val saved = remember(product) { store.loadServers() }
    var name by remember { mutableStateOf(product.title) }
    var url by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    Frame(product.title, "Configura o utiliza una conexi贸n guardada", onBack) {
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
        ) {
            saved.forEach { server ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 7.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PANEL)
                        .clickable { onDone() }
                        .padding(14.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(server.name, color = TXT, fontWeight = FontWeight.Bold)
                        Text(server.baseUrl, color = MUTED, fontSize = 11.sp)
                    }
                    Text("ENTRAR 鈫�", color = CYAN)
                }
            }

            if (saved.isNotEmpty()) {
                Text("O A脩ADIR OTRA CONEXI脫N", color = CYAN, fontSize = 12.sp)
                Spacer(Modifier.height(7.dp))
            }
            Field(name, { name = it }, "Nombre")
            Spacer(Modifier.height(7.dp))
            Field(url, { url = it }, "URL del servidor")
            Spacer(Modifier.height(7.dp))
            Field(user, { user = it }, "Usuario")
            Spacer(Modifier.height(7.dp))
            Field(pass, { pass = it }, "Contrase帽a", password = true)
            if (error.isNotBlank()) {
                Text(error, color = Color(0xFFFF7777))
            }
            Spacer(Modifier.height(12.dp))
            ActionButton(if (busy) "COMPROBANDO..." else "COMPROBAR Y GUARDAR", !busy) {
                if (url.isBlank() || user.isBlank() || pass.isBlank()) {
                    error = "Completa URL, usuario y contrase帽a."
                } else {
                    scope.launch {
                        busy = true
                        error = ""
                        try {
                            val server = XtreamServer(
                                UUID.randomUUID().toString(),
                                name.ifBlank { product.title },
                                url.trim(), user.trim(), pass
                            )
                            api.authenticate(server)
                            val all = store.loadServers()
                                .filterNot { it.name == server.name } + server
                            check(store.saveServers(all)) {
                                "No se pudo guardar la conexi贸n cifrada."
                            }
                            onDone()
                        } catch (e: Exception) {
                            error = e.message ?: "Error de conexi贸n."
                        } finally {
                            busy = false
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomePage(
    profile: UserProfile?,
    product: Product,
    onProducts: () -> Unit,
    onProfile: () -> Unit,
    onConfigure: () -> Unit
) {
    val context = LocalContext.current
    val store = remember(product) { EncryptedServerStore(context, product.namespace) }
    val api = remember { XtreamApi() }
    val servers = remember(product) { store.loadServers() }
    var server by remember { mutableStateOf(servers.firstOrNull()) }
    var movies by remember { mutableStateOf(emptyList<XtreamContent>()) }
    var live by remember { mutableStateOf(emptyList<XtreamContent>()) }
    var series by remember { mutableStateOf(emptyList<XtreamContent>()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(Tab.HOME) }
    var playing by remember { mutableStateOf<XtreamContent?>(null) }
    val continueWatching = remember { mutableStateListOf<XtreamContent>() }

    fun openContent(item: XtreamContent) {
        continueWatching.removeAll { it.id == item.id && it.kind == item.kind }
        continueWatching.add(0, item)
        while (continueWatching.size > 20) continueWatching.removeAt(continueWatching.lastIndex)
        playing = item
    }

    var settings by remember { mutableStateOf(false) }
    var care by remember { mutableStateOf(false) }

    LaunchedEffect(server) {
        val active = server ?: return@LaunchedEffect
        loading = true
        error = ""
        try {
            movies = api.getContent(active, XtreamKind.MOVIE)
            live = api.getContent(active, XtreamKind.LIVE)
            series = api.getContent(active, XtreamKind.SERIES)
        } catch (e: Exception) {
            error = e.message ?: "No se pudo cargar el cat谩logo."
        } finally {
            loading = false
        }
    }

    val activeServer = server
    val selected = playing
    if (activeServer != null && selected != null && selected.kind != XtreamKind.SERIES) {
        PlayerPage(selected.name, makeUrl(activeServer, selected)) { playing = null }
        return
    }

    if (settings) {
        Frame("Ajustes", "Configuraci贸n de M327 PLUS", { settings = false }) {
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                Text(
                    "Perfil: ${profile?.name.orEmpty()}  路  Producto: ${product.title}",
                    color = MUTED
                )
                ActionButton("CAMBIAR SERVIDOR") { settings = false; onProducts() }
                ActionButton("CAMBIAR PERFIL") { settings = false; onProfile() }
                ActionButton("CONFIGURAR CONEXI脫N") { settings = false; onConfigure() }
                Spacer(Modifier.height(10.dp))
                ActionButton("M327 CARE 路 DIAGN脫STICO") { care = true }
            }
        }
        return
    }

    if (care) {
        M327CarePage(onBack = { care = false })
        return
    }

    Column(Modifier.fillMaxSize().background(BG)) {
        Header(profile?.name ?: "Principal", search, { search = it }, onProfile)
        if (tab == Tab.HOME) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 8.dp, end = 8.dp, bottom = 24.dp, top = 2.dp
                ),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                item {
                    Hero(
                        movies.firstOrNull(),
                        { movies.firstOrNull()?.let { openContent(it) } },
                        { tab = Tab.MOVIES }
                    )
                }
                item { Navigation(tab) { tab = it } }
                if (loading) {
                    item {
                        LinearProgressIndicator(
                            Modifier.fillMaxWidth(), color = PURPLE
                        )
                    }
                }
                if (error.isNotBlank()) {
                    item {
                        Text(
                            error, color = Color(0xFFFF7777),
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                    }
                }
                item {
                    Carousel(
                        "馃敟  Top 10 pel铆culas", movies.take(10), false, true,
                        { openContent(it) },
                        "El servidor no entrega estad铆sticas de reproducciones; se muestran t铆tulos del cat谩logo, no un ranking medido."
                    )
                }
                item {
                    Carousel(
                        "馃幀  Pel铆culas reci茅n agregadas", movies.take(20), true, false,
                        { openContent(it) }, "No hay pel铆culas disponibles."
                    )
                }
                item {
                    Carousel(
                        "馃摵  Canales m谩s vistos", live.take(20), true, false,
                        { openContent(it) },
                        "No hay canales disponibles. Orden del cat谩logo del servidor; no son m茅tricas de audiencia."
                    )
                }
                item {
                    Carousel(
                        "馃弳  Series destacadas", series.take(10), false, true,
                        { tab = Tab.SERIES },
                        "No hay series disponibles. Selecci贸n del cat谩logo, no ranking de reproducciones."
                    )
                }
                item {
                    Carousel(
                        "鉁�  Series reci茅n agregadas", series.take(20), false, false,
                        { tab = Tab.SERIES }, "No hay series disponibles."
                    )
                }
                item {
                    Carousel(
                        "鈻�  Continuar viendo", continueWatching.toList(), true, false,
                        { openContent(it) },
                        "Aqu铆 aparecer谩 el contenido que abras: pel铆culas, series y TV en vivo."
                    )
                }
            }
        } else {
            CatalogSection(
                tab, movies, live, series, search, { search = it },
                { tab = Tab.HOME }, { openContent(it) }, { settings = true }
            )
        }
    }
}

@Composable
private fun Header(
    profileName: String,
    search: String,
    onSearch: (String) -> Unit,
    onProfile: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().background(BG).padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.width(205.dp)
        ) {
            Text("M327", color = TXT, fontSize = 31.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.width(5.dp))
            Text("PLUS", color = VIOLET, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
        }
        Row(
            Modifier.weight(1f).height(44.dp).clip(CircleShape)
                .background(Color(0xFF17182A)).border(1.dp, STROKE, CircleShape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, null, tint = MUTED, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(9.dp))
            Box(Modifier.fillMaxWidth()) {
                if (search.isEmpty()) {
                    Text("Buscar pel铆culas, series o canales...", color = MUTED, fontSize = 13.sp)
                }
                BasicTextField(
                    search, onSearch, singleLine = true,
                    textStyle = LocalTextStyle.current.copy(color = TXT, fontSize = 13.sp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        IconButton(onClick = {}) {
            Icon(Icons.Default.Notifications, null, tint = TXT, modifier = Modifier.size(25.dp))
        }
        IconButton(onClick = onProfile) {
            Icon(Icons.Default.Person, null, tint = TXT, modifier = Modifier.size(30.dp))
        }
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.padding(start = 8.dp)
        ) {
            Text(profileName, color = TXT, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("M327 PLUS", color = MUTED, fontSize = 9.sp)
        }
    }
}

@Composable
private fun Hero(movie: XtreamContent?, onPlay: () -> Unit, onExplore: () -> Unit) {
    BoxWithConstraints(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp)
            .heightIn(min = 205.dp, max = 270.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(1.dp, VIOLET.copy(.85f), RoundedCornerShape(22.dp))
            .background(Color(0xFF15152C))
    ) {
        val wide = maxWidth
        if (movie != null && movie.iconUrl.isNotBlank()) {
            Artwork(movie.iconUrl, Modifier.fillMaxSize())
        } else {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF32105F), Color(0xFF18274A), Color(0xFF101426))
                    )
                )
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    0f to Color(0xFF100B20).copy(.98f),
                    .48f to Color(0xFF100B20).copy(.78f),
                    1f to Color.Transparent
                )
            )
        )
        Column(
            Modifier.fillMaxHeight().width(wide * .57f)
                .padding(start = 28.dp, top = 22.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                if (movie != null) "ESTRENO  路  PEL脥CULA" else "TU ENTRETENIMIENTO",
                color = CYAN, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                movie?.name ?: "TODO EN UN SOLO LUGAR",
                color = TXT, fontSize = if (wide < 600.dp) 25.sp else 32.sp,
                lineHeight = if (wide < 600.dp) 29.sp else 36.sp,
                fontWeight = FontWeight.Black, maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(7.dp))
            Text(
                "Descubre pel铆culas, series y televisi贸n en vivo.",
                color = TXT.copy(.84f), fontSize = 13.sp, maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Button(
                    onClick = onPlay,
                    colors = ButtonDefaults.buttonColors(containerColor = PURPLE),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 7.dp)
                ) {
                    Text("鈻�  Reproducir", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onExplore,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 7.dp)
                ) { Text("+  Mi lista", fontSize = 12.sp) }
            }
        }
    }
}

@Composable
private fun Navigation(selected: Tab, onSelect: (Tab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        val icons = listOf("鈱�", "馃摵", "馃幀", "鈻�", "鈿�", "馃Ц", "鈽�", "鈬�", "馃", "鈿�")
        Tab.values().forEachIndexed { index, item ->
            Column(
                Modifier.widthIn(min = 88.dp).height(65.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (item == selected) {
                            Brush.verticalGradient(
                                listOf(Color(0xFF5A13B7), Color(0xFF241047))
                            )
                        } else {
                            Brush.verticalGradient(
                                listOf(Color(0xFF17182B), Color(0xFF111222))
                            )
                        }
                    )
                    .border(
                        1.dp, if (item == selected) VIOLET else STROKE,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelect(item) }.focusable()
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(icons[index], fontSize = 19.sp)
                Text(
                    item.label, color = TXT, fontSize = 10.sp,
                    maxLines = 1, fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun Carousel(
    title: String,
    content: List<XtreamContent>,
    landscape: Boolean,
    ranked: Boolean,
    onClick: (XtreamContent) -> Unit,
    empty: String
) {
    Column {
        Text(
            title, color = TXT, fontSize = 19.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 15.dp, end = 15.dp, bottom = 7.dp)
        )
        if (content.isEmpty()) {
            Text(
                empty, color = MUTED, fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
            )
        } else {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                content.forEachIndexed { index, item ->
                    Column(
                        Modifier.width(if (ranked) 205.dp else if (landscape) 220.dp else 165.dp)
                            .clickable { onClick(item) }.focusable()
                    ) {
                        Box(Modifier.fillMaxWidth()) {
                            Artwork(
                                item.iconUrl,
                                Modifier.fillMaxWidth().height(
                                    if (ranked) 118.dp else if (landscape) 112.dp else 145.dp
                                )
                            )
                            if (ranked) {
                                Text(
                                    "${index + 1}", color = VIOLET, fontSize = 45.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.align(Alignment.BottomStart)
                                        .background(BG.copy(.82f), RoundedCornerShape(topEnd = 10.dp))
                                        .padding(horizontal = 8.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            item.name, color = TXT, fontSize = 12.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Artwork(url: String, modifier: Modifier = Modifier) {
    val bitmap by produceState<android.graphics.Bitmap?>(null, url) {
        value = if (url.startsWith("http://") || url.startsWith("https://")) {
            withContext(Dispatchers.IO) {
                try {
                    URL(url).openStream().use { BitmapFactory.decodeStream(it) }
                } catch (_: Exception) {
                    null
                }
            }
        } else null
    }
    Box(
        modifier.clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(listOf(Color(0xFF33215A), Color(0xFF1C2342)))
            )
            .border(1.dp, STROKE, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap!!.asImageBitmap(), null, Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Text("M327", color = CYAN, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CatalogSection(
    tab: Tab,
    movies: List<XtreamContent>,
    live: List<XtreamContent>,
    series: List<XtreamContent>,
    search: String,
    onSearch: (String) -> Unit,
    onBack: () -> Unit,
    onPlay: (XtreamContent) -> Unit,
    onSettings: () -> Unit
) {
    val source = when (tab) {
        Tab.LIVE -> live
        Tab.MOVIES -> movies
        Tab.SERIES -> series
        else -> emptyList()
    }
    val filtered = if (search.isBlank()) source else source.filter {
        it.name.contains(search, true)
    }

    Column(Modifier.fillMaxSize().background(BG).padding(17.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, null)
                Text("Inicio")
            }
            Spacer(Modifier.weight(1f))
            if (tab == Tab.SETTINGS) {
                TextButton(onClick = onSettings) { Text("Ajustes") }
            }
        }
        Text(tab.label, color = TXT, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))

        if (tab in listOf(
                Tab.SPORTS, Tab.KIDS, Tab.LIST, Tab.DOWNLOADS, Tab.AI, Tab.SETTINGS
            )
        ) {
            Text(
                when (tab) {
                    Tab.SPORTS -> "M327 Sports: m贸dulo deportivo pendiente de integraci贸n."
                    Tab.KIDS -> "Perfil infantil disponible; filtros parentales efectivos pendientes."
                    Tab.LIST -> "Mi Lista: guardado de favoritos pendiente."
                    Tab.DOWNLOADS -> "Biblioteca de descargas pendiente."
                    Tab.AI -> "M327 AI: falta configurar e integrar el proveedor."
                    else -> "Configuraci贸n de perfil, servidor y aplicaci贸n."
                },
                color = MUTED
            )
        } else {
            Field(search, onSearch, "Buscar en ${tab.label}")
            Spacer(Modifier.height(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { "${it.kind}_${it.id}" }) { item ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(PANEL).clickable { onPlay(item) }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Artwork(item.iconUrl, Modifier.size(76.dp, 62.dp))
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                item.name, color = TXT, fontWeight = FontWeight.SemiBold,
                                maxLines = 2
                            )
                            Text("Categor铆a ${item.categoryId}", color = MUTED, fontSize = 11.sp)
                        }
                        Text("鈻�", color = CYAN)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerPage(title: String, url: String, onBack: () -> Unit) {
    val context = LocalContext.current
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
            Icon(Icons.Default.ArrowBack, null)
            Text("  $title")
        }
        AndroidView(
            factory = { PlayerView(it).apply { this.player = player } },
            modifier = Modifier.fillMaxWidth().weight(1f),
            update = { it.player = player }
        )
    }
}

@Composable
private fun Frame(
    title: String,
    subtitle: String,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(BG)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        if (onBack != null) {
            TextButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, null)
                Text("  VOLVER")
            }
        }
        Text(title, color = TXT, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
        Text(subtitle, color = MUTED, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        // Contenedor con peso: las pantallas internas pueden repartir el espacio
        // entre listas, formularios desplazables y botones fijos.
        Column(
            Modifier.fillMaxWidth().weight(1f),
            content = content
        )
    }
}

@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    password: Boolean = false,
    numeric: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (password) {
            PasswordVisualTransformation()
        } else {
            androidx.compose.ui.text.input.VisualTransformation.None
        },
        keyboardOptions = if (numeric) {
            KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
        } else {
            KeyboardOptions.Default
        },
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ActionButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = PURPLE),
        shape = RoundedCornerShape(13.dp)
    ) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}

/** M327 CARE: diagn贸stico local y registro de cierres inesperados. */
private object M327Care {
    private const val TAG = "M327_CARE"
    private const val CRASH_FILE = "m327-care-last-crash.txt"
    @Volatile private var installed = false

    fun install(activity: ComponentActivity) {
        if (installed) return
        installed = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                fun redact(value: String): String = value
                    .replace(Regex("https?://\\S+"), "[URL REDACTADA]")
                    .replace(Regex("(?i)(password|passwd|token)=[^&\\s]+"), "[DATO REDACTADO]")
                val report = buildString {
                    appendLine("M327 CARE - CRASH REPORT")
                    appendLine("Fecha: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(java.util.Date())}")
                    appendLine("Hilo: ${thread.name}")
                    appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                    appendLine("Tipo: ${error.javaClass.name}")
                    appendLine("Mensaje: ${redact(error.message ?: "Sin mensaje")}")
                    appendLine("\nSTACKTRACE")
                    append(redact(error.stackTraceToString()))
                }
                File(activity.filesDir, CRASH_FILE).writeText(report, Charsets.UTF_8)
                Log.e(TAG, "Se guard贸 un informe de cierre inesperado", error)
            } catch (_: Exception) { }
            previous?.uncaughtException(thread, error)
        }
    }

    fun lastCrash(context: android.content.Context): String? = try {
        File(context.filesDir, CRASH_FILE).takeIf { it.exists() }?.readText(Charsets.UTF_8)
    } catch (_: Exception) { null }

    fun buildReport(context: android.content.Context): String {
        val info = try {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        } catch (_: Exception) { null }
        val freeMb = android.os.StatFs(context.filesDir.absolutePath).availableBytes / (1024L * 1024L)
        val profileStatus = try {
            "OK (${ProfileStore(context).loadProfiles().size} perfiles)"
        } catch (e: Exception) {
            "ERROR: ${e.javaClass.simpleName}: ${e.message ?: "sin detalle"}"
        }
        return buildString {
            appendLine("M327 CARE - INFORME DE DIAGN脫STICO")
            appendLine("Fecha: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(java.util.Date())}")
            appendLine("Aplicaci贸n: ${info?.versionName ?: "desconocida"} (${info?.versionCode ?: 0})")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Dispositivo: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Almacenamiento libre: ${freeMb} MB")
            appendLine("Persistencia de perfiles: $profileStatus")
            appendLine("Cierre inesperado registrado: ${if (lastCrash(context) == null) "No" else "S铆"}")
            appendLine("\nPrivacidad: no se incluyen credenciales ni contrase帽as Xtream.")
        }
    }

    fun clearCrash(context: android.content.Context) {
        try { File(context.filesDir, CRASH_FILE).delete() } catch (_: Exception) { }
    }
}

@Composable
private fun M327CarePage(onBack: () -> Unit) {
    val context = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    val report = remember(refresh) { M327Care.buildReport(context) }
    val crash = remember(refresh) { M327Care.lastCrash(context) }
    Frame("M327 CARE", "Centro de diagn贸stico y mantenimiento", onBack) {
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            Text("ESTADO DEL SISTEMA", color = CYAN, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(report, color = TXT, fontSize = 13.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(14.dp))
            Text("脷LTIMO CIERRE INESPERADO", color = if (crash == null) CYAN else Color(0xFFFF7777), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(crash ?: "No hay cierres inesperados registrados desde que M327 CARE fue instalado.",
                color = MUTED, fontSize = 11.sp, lineHeight = 15.sp,
                maxLines = 24, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(12.dp))
            ActionButton("VOLVER A ANALIZAR") { refresh++ }
            Spacer(Modifier.height(8.dp))
            ActionButton("EXPORTAR INFORME") {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "M327 CARE - Diagn贸stico")
                    putExtra(Intent.EXTRA_TEXT, report + "\n\n" + (crash ?: "Sin informe de cierre."))
                }
                context.startActivity(Intent.createChooser(send, "Compartir informe M327 CARE"))
            }
            if (crash != null) {
                TextButton(onClick = { M327Care.clearCrash(context); refresh++ }) {
                    Text("BORRAR INFORME DE CIERRE", color = MUTED)
                }
            }
        }
    }
}

private fun makeUrl(server: XtreamServer, item: XtreamContent): String {
    val base = server.baseUrl.trim().trimEnd('/').removeSuffix("/player_api.php")
    val type = if (item.kind == XtreamKind.LIVE) "live" else "movie"
    val extension = if (item.kind == XtreamKind.LIVE) {
        "ts"
    } else {
        item.containerExtension.ifBlank { "mp4" }
    }
    return "$base/$type/${Uri.encode(server.username)}/${Uri.encode(server.password)}/${Uri.encode(item.id)}.$extension"
}
