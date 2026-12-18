package com.wasel.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalLayoutDirection
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions

private val Navy = Color(0xFF20334D)
private val Blue = Color(0xFF527AA8)
private val Pale = Color(0xFFF3F6FA)
private val Muted = Color(0xFF738095)
private val auth by lazy { FirebaseAuth.getInstance() }
private val db by lazy { FirebaseFirestore.getInstance() }
private val functions by lazy { FirebaseFunctions.getInstance() }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { WaselApp() }
    }
}

private enum class Page { LOGIN, HOME, CONTACTS, MESSAGES, SETTINGS, CALL }

@Composable
fun WaselApp() {
    var page by remember { mutableStateOf(if (auth.currentUser != null) Page.HOME else Page.LOGIN) }
    var displayName by remember { mutableStateOf(auth.currentUser?.displayName ?: "") }
    var currentEmail by remember { mutableStateOf(auth.currentUser?.email ?: "") }
    var callTarget by remember { mutableStateOf("") }
    val contacts = remember { mutableStateListOf<Pair<String, String>>() }
    var alert by remember { mutableStateOf("") }

    MaterialTheme(colorScheme = lightColorScheme(primary = Navy, secondary = Blue, background = Pale, surface = Color.White)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(Modifier.fillMaxSize(), color = Pale) {
                when (page) {
                    Page.LOGIN -> LoginScreen(onSuccess = { name, email ->
                        displayName = name; currentEmail = email; page = Page.HOME
                    })
                    Page.HOME -> HomeScreen(displayName, onContacts = { page = Page.CONTACTS }, onMessages = { page = Page.MESSAGES }, onSettings = { page = Page.SETTINGS }, onCall = {
                        callTarget = contacts.firstOrNull()?.first ?: "جهة اتصال"; page = Page.CALL
                    })
                    Page.CONTACTS -> ContactsScreen(contacts, onAdd = { email, done ->
                        val normalized = email.trim().lowercase()
                        if (!normalized.contains("@")) { done("أدخل بريداً إلكترونياً صحيحاً."); return@ContactsScreen }
                        functions.getHttpsCallable("searchUserByEmail").call(mapOf("email" to normalized))
                            .addOnSuccessListener { response ->
                                @Suppress("UNCHECKED_CAST")
                                val data = response.data as? Map<String, Any>
                                val uid = if (data?.get("found") == false) null else data?.get("uid") as? String
                                val label = data?.get("displayName") as? String ?: normalized
                                val me = auth.currentUser?.uid
                                if (uid == null) done("لم نعثر على مستخدم بهذا البريد.")
                                else if (me == null) done("سجّل الدخول أولاً.")
                                else db.collection("users").document(me).collection("contacts").document(uid)
                                    .set(mapOf("email" to normalized, "displayName" to label))
                                    .addOnSuccessListener { contacts.add(label to normalized); done("تمت إضافة جهة الاتصال.") }
                                    .addOnFailureListener { done("تعذرت الإضافة. تحقق من إعدادات قاعدة البيانات.") }
                            }.addOnFailureListener { done("تعذر البحث. تأكد من نشر Cloud Function searchUserByEmail.") }
                    }, onCall = { email -> callTarget = email; page = Page.CALL }, onBack = { page = Page.HOME })
                    Page.MESSAGES -> SimplePage("الرسائل", "سيتم تفعيل المحادثات في المرحلة التالية بعد إعداد قواعد Firestore.") { page = Page.HOME }
                    Page.SETTINGS -> SettingsScreen(currentEmail, onLogout = {
                        auth.signOut(); contacts.clear(); displayName = ""; currentEmail = ""; page = Page.LOGIN
                    }, onBack = { page = Page.HOME })
                    Page.CALL -> CallScreen(callTarget) { page = Page.HOME }
                }
                if (alert.isNotBlank()) AlertDialog(onDismissRequest = { alert = "" }, confirmButton = { TextButton(onClick = { alert = "" }) { Text("حسناً") } }, text = { Text(alert) })
            }
        }
    }
}

@Composable
private fun LoginScreen(onSuccess: (String, String) -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var register by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(76.dp).background(Navy, CircleShape), contentAlignment = Alignment.Center) { Text("و", color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(10.dp)); Text("واصل", fontSize = 36.sp, fontWeight = FontWeight.Bold, color = Navy)
        Text("W A S E L", fontSize = 12.sp, color = Blue)
        Spacer(Modifier.height(26.dp))
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(20.dp)) {
                Text(if (register) "إنشاء حساب" else "تسجيل الدخول", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Navy)
                Spacer(Modifier.height(14.dp))
                if (register) { OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("الاسم الظاهر") }, singleLine = true); Spacer(Modifier.height(9.dp)) }
                OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), label = { Text("البريد الإلكتروني") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                Spacer(Modifier.height(9.dp))
                OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text("كلمة المرور (6 أحرف على الأقل)") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                if (error.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                Spacer(Modifier.height(16.dp))
                Button(onClick = {
                    if (!email.contains("@") || password.length < 6 || (register && name.isBlank())) { error = "تحقق من البريد وكلمة المرور والاسم."; return@Button }
                    busy = true; error = ""
                    val e = email.trim().lowercase()
                    if (register) {
                        auth.createUserWithEmailAndPassword(e, password).addOnCompleteListener { task ->
                            busy = false
                            if (task.isSuccessful) {
                                val user = auth.currentUser!!
                                val profile = mapOf("uid" to user.uid, "email" to e, "displayName" to name.trim())
                                db.collection("users").document(user.uid).set(profile)
                                    .addOnSuccessListener { onSuccess(name.trim(), e) }
                                    .addOnFailureListener { error = "تم إنشاء الحساب، لكن تعذر حفظ الملف الشخصي. راجع Firestore."; onSuccess(name.trim(), e) }
                            } else error = task.exception?.localizedMessage ?: "تعذر إنشاء الحساب."
                        }
                    } else {
                        auth.signInWithEmailAndPassword(e, password).addOnCompleteListener { task ->
                            busy = false
                            if (task.isSuccessful) {
                                val user = auth.currentUser!!
                                db.collection("users").document(user.uid).get().addOnSuccessListener { doc ->
                                    onSuccess(doc.getString("displayName") ?: e.substringBefore("@"), e)
                                }.addOnFailureListener { onSuccess(e.substringBefore("@"), e) }
                            } else error = task.exception?.localizedMessage ?: "تعذر تسجيل الدخول."
                        }
                    }
                }, Modifier.fillMaxWidth().height(50.dp), enabled = !busy, shape = RoundedCornerShape(14.dp)) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp) else Text(if (register) "إنشاء الحساب" else "دخول")
                }
                TextButton(onClick = { register = !register; error = "" }, Modifier.fillMaxWidth()) { Text(if (register) "لدي حساب بالفعل" else "إنشاء حساب جديد") }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("يتطلب ملف إعداد Firebase لإتمام التسجيل والدخول.", color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun HomeScreen(name: String, onContacts: () -> Unit, onMessages: () -> Unit, onSettings: () -> Unit, onCall: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column { Text("مرحباً، $name", color = Muted, fontSize = 14.sp); Text("واصل WASEL", color = Navy, fontSize = 28.sp, fontWeight = FontWeight.Bold) }
            IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, contentDescription = "الإعدادات", tint = Navy) }
        }
        Spacer(Modifier.height(22.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Navy), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Text("ابقَ على تواصل", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("مكالماتك ورسائلك في مكان واحد", color = Color(0xFFDCE6F2))
                Spacer(Modifier.height(14.dp))
                Button(onClick = onCall, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Navy)) { Icon(Icons.Default.VideoCall, null); Spacer(Modifier.width(7.dp)); Text("معاينة شاشة المكالمة") }
            }
        }
        Spacer(Modifier.height(18.dp)); Text("الخدمات", color = Navy, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Feature("جهات الاتصال", "إضافة مستخدمين عبر البريد الإلكتروني", Icons.Default.PersonAdd, onContacts)
        Feature("الرسائل", "واجهة المحادثات", Icons.Default.Chat, onMessages)
        Feature("الإعدادات", "بيانات الحساب وتسجيل الخروج", Icons.Default.Settings, onSettings)
        Spacer(Modifier.weight(1f))
        Text("تسجيل الحسابات وجهات الاتصال يستخدم Firebase بعد إعداده. المكالمات والرسائل لم تُفعّل بعد.", color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Feature(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, action: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable { action() }, shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Blue, modifier = Modifier.size(29.dp)); Spacer(Modifier.width(13.dp))
            Column { Text(title, color = Navy, fontWeight = FontWeight.SemiBold, fontSize = 16.sp); Text(subtitle, color = Muted, fontSize = 12.sp) }
        }
    }
}

@Composable
private fun ContactsScreen(contacts: MutableList<Pair<String, String>>, onAdd: (String, (String) -> Unit) -> Unit, onCall: (String) -> Unit, onBack: () -> Unit) {
    var email by remember { mutableStateOf("") }; var message by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Header("جهات الاتصال", onBack); Spacer(Modifier.height(14.dp))
        OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), label = { Text("البريد الإلكتروني للشخص") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
        Spacer(Modifier.height(9.dp))
        Button(onClick = { busy = true; onAdd(email) { message = it; busy = false; if (it.startsWith("تمت")) email = "" } }, Modifier.fillMaxWidth(), enabled = !busy) { if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White) else Text("إضافة جهة اتصال") }
        if (message.isNotBlank()) Text(message, color = Blue, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(18.dp)); Text("جهات الاتصال المضافة", color = Navy, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        if (contacts.isEmpty()) Text("لم تضف جهات اتصال بعد.", color = Muted, modifier = Modifier.padding(top = 12.dp))
        LazyColumn { items(contacts) { contact -> Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Column { Text(contact.first, color = Navy); Text(contact.second, color = Muted, fontSize = 11.sp) }; IconButton(onClick = { onCall(contact.second) }) { Icon(Icons.Default.VideoCall, null, tint = Blue) } }
        } } }
    }
}

@Composable
private fun SimplePage(title: String, description: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp)) { Header(title, onBack); Spacer(Modifier.height(28.dp)); Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(description, color = Muted, textAlign = TextAlign.Center) } }
}

@Composable
private fun SettingsScreen(email: String, onLogout: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Header("الإعدادات", onBack); Spacer(Modifier.height(22.dp)); Text("البريد الإلكتروني", color = Muted, fontSize = 12.sp)
        Text(email, color = Navy, fontSize = 17.sp); Spacer(Modifier.height(22.dp))
        OutlinedButton(onClick = onLogout, Modifier.fillMaxWidth()) { Text("تسجيل الخروج") }
    }
}

@Composable
private fun CallScreen(target: String, onEnd: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Navy).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(100.dp).background(Color(0xFF3D526E), CircleShape), contentAlignment = Alignment.Center) { Text(target.take(1).uppercase(), color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(18.dp)); Text(target, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("معاينة شاشة المكالمة فقط", color = Color(0xFFDCE6F2), fontSize = 13.sp)
        Spacer(Modifier.height(28.dp)); Text("الاتصال المرئي الحقيقي يحتاج ربط WebRTC وخادم إشارات.", color = Color(0xFFDCE6F2), fontSize = 12.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(30.dp)); Button(onClick = onEnd, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB94343))) { Icon(Icons.Default.Call, null); Spacer(Modifier.width(8.dp)); Text("إنهاء") }
    }
}

@Composable
private fun Header(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { TextButton(onClick = onBack) { Text("رجوع") }; Spacer(Modifier.width(6.dp)); Text(title, color = Navy, fontSize = 23.sp, fontWeight = FontWeight.Bold) }
}
