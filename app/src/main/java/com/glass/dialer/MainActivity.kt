package com.glass.dialer

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.* 
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFF0B2A44)
private val Accent = Color(0xFF0A84FF)
private val Muted = Color(0xFF4F6D87)
private val Green = Color(0xFF34C759)
private val Red = Color(0xFFFF3B30)

data class Contact(val name: String, val number: String)
data class RecentCall(val name: String?, val number: String, val type: Int, val date: Long)

fun Modifier.glass(shape: Shape): Modifier = this
    .clip(shape)
    .background(Brush.linearGradient(listOf(Color(0xB3FFFFFF), Color(0x558FD3FF))))
    .border(
        1.dp,
        Brush.linearGradient(listOf(Color(0xF2FFFFFF), Color(0x40FFFFFF), Color(0xA6FFFFFF))),
        shape
    )

fun hasPerm(ctx: Context, p: String): Boolean =
    ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

fun placeCall(ctx: Context, raw: String) {
    val n = raw.trim()
    if (n.isEmpty()) return
    val uri = Uri.parse("tel:" + Uri.encode(n))
    val action = if (hasPerm(ctx, Manifest.permission.CALL_PHONE)) Intent.ACTION_CALL else Intent.ACTION_DIAL
    try {
        ctx.startActivity(Intent(action, uri))
    } catch (_: Exception) {
    }
}

fun loadContacts(ctx: Context): List<Contact> {
    val list = mutableListOf<Contact>()
    try {
        val nameCol = ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
        val numCol = ContactsContract.CommonDataKinds.Phone.NUMBER
        ctx.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(nameCol, numCol),
            null,
            null,
            "$nameCol COLLATE NOCASE ASC"
        )?.use { c ->
            val iName = c.getColumnIndex(nameCol)
            val iNum = c.getColumnIndex(numCol)
            while (c.moveToNext()) {
                list.add(Contact(c.getString(iName) ?: "", c.getString(iNum) ?: ""))
            }
        }
    } catch (_: Exception) {
    }
    return list.distinctBy { it.name + it.number.filter { ch -> ch.isDigit() } }
}

fun loadRecents(ctx: Context): List<RecentCall> {
    val out = mutableListOf<RecentCall>()
    try {
        ctx.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.NUMBER,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE
            ),
            null,
            null,
            "${CallLog.Calls.DATE} DESC"
        )?.use { c ->
            val iName = c.getColumnIndex(CallLog.Calls.CACHED_NAME)
            val iNum = c.getColumnIndex(CallLog.Calls.NUMBER)
            val iType = c.getColumnIndex(CallLog.Calls.TYPE)
            val iDate = c.getColumnIndex(CallLog.Calls.DATE)
            while (c.moveToNext() && out.size < 100) {
                out.add(
                    RecentCall(
                        c.getString(iName),
                        c.getString(iNum) ?: "",
                        c.getInt(iType),
                        c.getLong(iDate)
                    )
                )
            }
        }
    } catch (_: Exception) {
    }
    return out
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MaterialTheme { App() } }
    }
}

@Composable
fun App() {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var refresh by remember { mutableIntStateOf(0) }
    var number by remember { mutableStateOf("") }

    val permissions = arrayOf(
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.CALL_PHONE
    )
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refresh++ }
    LaunchedEffect(Unit) { launcher.launch(permissions) }

    val contacts = remember(refresh) {
        if (hasPerm(ctx, Manifest.permission.READ_CONTACTS)) loadContacts(ctx) else emptyList()
    }
    val recents = remember(refresh, tab) {
        if (hasPerm(ctx, Manifest.permission.READ_CALL_LOG)) loadRecents(ctx) else emptyList()
    }
    val canContacts = hasPerm(ctx, Manifest.permission.READ_CONTACTS)
    val canLog = hasPerm(ctx, Manifest.permission.READ_CALL_LOG)

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFFDDF3FF), Color(0xFF93D5FF), Color(0xFFCFEBFF))
                )
            )
    ) {
        Box(
            Modifier
                .offset(x = (-80).dp, y = 60.dp)
                .size(280.dp)
                .background(
                    Brush.radialGradient(listOf(Color(0xAAFFFFFF), Color.Transparent)),
                    CircleShape
                )
        )
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 80.dp, y = (-120).dp)
                .size(300.dp)
                .background(
                    Brush.radialGradient(listOf(Color(0x8836A8FF), Color.Transparent)),
                    CircleShape
                )
        )

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> KeypadScreen(
                        number = number,
                        onChange = { number = it },
                        onCall = { placeCall(ctx, number) }
                    )
                    1 -> RecentsScreen(
                        recents = recents,
                        allowed = canLog,
                        onAsk = { launcher.launch(permissions) },
                        onCall = { placeCall(ctx, it) }
                    )
                    else -> ContactsScreen(
                        contacts = contacts,
                        allowed = canContacts,
                        onAsk = { launcher.launch(permissions) },
                        onCall = { placeCall(ctx, it) }
                    )
                }
            }
            TabBar(tab) { tab = it }
        }
    }
}

@Composable
fun TabBar(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .fillMaxWidth()
            .glass(RoundedCornerShape(32.dp))
            .padding(vertical = 10.dp)
    ) {
        TabItem(Modifier.weight(1f), selected == 0, "Keypad", Icons.Filled.Dialpad) { onSelect(0) }
        TabItem(Modifier.weight(1f), selected == 1, "Recents", Icons.Filled.AccessTime) { onSelect(1) }
        TabItem(Modifier.weight(1f), selected == 2, "Contacts", Icons.Filled.Person) { onSelect(2) }
    }
}

@Composable
fun TabItem(
    modifier: Modifier,
    selected: Boolean,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val color = if (selected) Accent else Muted
    Column(
        modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = color)
        Text(label, color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun KeypadScreen(number: String, onChange: (String) -> Unit, onCall: () -> Unit) {
    val keys = listOf(
        listOf("1" to "", "2" to "ABC", "3" to "DEF"),
        listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
        listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
        listOf("*" to "", "0" to "+", "#" to "")
    )
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(72.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                number,
                color = Ink,
                fontSize = if (number.length > 12) 28.sp else 38.sp,
                fontWeight = FontWeight.Light,
                maxLines = 1
            )
            if (number.isNotEmpty()) {
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .size(48.dp)
                        .clickable { onChange(number.dropLast(1)) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.Backspace, "Delete", tint = Muted)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        keys.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                row.forEach { (digit, sub) ->
                    Box(
                        Modifier
                            .size(74.dp)
                            .glass(CircleShape)
                            .clickable { onChange(number + digit) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(digit, color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Light)
                            if (sub.isNotEmpty()) {
                                Text(sub, color = Muted, fontSize = 9.sp, letterSpacing = 2.sp)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        Box(
            Modifier
                .size(74.dp)
                .clip(CircleShape)
                .background(Green)
                .clickable { onCall() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Call, "Call", tint = Color.White)
        }
    }
}

@Composable
fun ScreenTitle(text: String) {
    Text(
        text,
        color = Ink,
        fontSize = 34.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 12.dp)
    )
}

@Composable
fun PermissionCard(message: String, onAsk: () -> Unit) {
    Column(
        Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .glass(RoundedCornerShape(24.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(message, color = Ink, fontSize = 15.sp)
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(Accent)
                .clickable { onAsk() }
                .padding(horizontal = 24.dp, vertical = 10.dp)
        ) {
            Text("Allow access", color = Color.White, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun RecentsScreen(
    recents: List<RecentCall>,
    allowed: Boolean,
    onAsk: () -> Unit,
    onCall: (String) -> Unit
) {
    val fmt = remember { SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()) }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Recents")
        if (!allowed) {
            PermissionCard("Allow call log access to see your recent calls.", onAsk)
        } else if (recents.isEmpty()) {
            Text("No recent calls", color = Muted, modifier = Modifier.padding(24.dp))
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(recents) { r ->
                    val missed = r.type == CallLog.Calls.MISSED_TYPE
                    val title = if (r.name.isNullOrBlank()) r.number else r.name
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .glass(RoundedCornerShape(22.dp))
                            .clickable { onCall(r.number) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val icon = when (r.type) {
                            CallLog.Calls.OUTGOING_TYPE -> Icons.AutoMirrored.Filled.CallMade
                            CallLog.Calls.MISSED_TYPE -> Icons.AutoMirrored.Filled.CallMissed
                            else -> Icons.AutoMirrored.Filled.CallReceived
                        }
                        Icon(icon, null, tint = if (missed) Red else Accent)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                title ?: "",
                                color = if (missed) Red else Ink,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                            Text(r.number, color = Muted, fontSize = 13.sp, maxLines = 1)
                        }
                        Text(fmt.format(Date(r.date)), color = Muted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun ContactsScreen(
    contacts: List<Contact>,
    allowed: Boolean,
    onAsk: () -> Unit,
    onCall: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val shown = remember(contacts, query) {
        if (query.isBlank()) contacts
        else contacts.filter { it.name.contains(query, true) || it.number.contains(query) }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Contacts")
        if (!allowed) {
            PermissionCard("Allow contacts access to see your contact list.", onAsk)
        } else {
            Box(
                Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .glass(RoundedCornerShape(50))
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                if (query.isEmpty()) Text("Search", color = Muted, fontSize = 16.sp)
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Ink, fontSize = 16.sp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(shown) { c ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .glass(RoundedCornerShape(22.dp))
                            .clickable { onCall(c.number) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Accent.copy(alpha = 0.75f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                c.name.take(1).uppercase(),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                c.name,
                                color = Ink,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                            Text(c.number, color = Muted, fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
} 
