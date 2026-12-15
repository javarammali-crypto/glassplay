package com.glassplay.app.ui.account

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.glassplay.app.Graph
import com.glassplay.app.account.AccountException
import com.glassplay.app.ui.components.GlassButton
import com.glassplay.app.ui.components.GlassTextField
import com.glassplay.app.ui.components.SweepLine
import com.glassplay.app.ui.components.TabStrip
import com.glassplay.app.ui.components.noRippleClick
import com.glassplay.app.ui.theme.AccentInk
import com.glassplay.app.ui.theme.AmbientBackground
import com.glassplay.app.ui.theme.Danger
import com.glassplay.app.ui.theme.GlassType
import com.glassplay.app.ui.theme.Ink
import com.glassplay.app.ui.theme.TextSecondary
import kotlinx.coroutines.launch

/** Sign in or create an account; shown until someone is signed in. */
@Composable
fun AuthScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var creating by rememberSaveable { mutableStateOf(false) }
    var firstName by rememberSaveable { mutableStateOf("") }
    var lastName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var busy by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var notice by rememberSaveable { mutableStateOf<String?>(null) }

    fun run(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        notice = null
        scope.launch {
            try {
                action()
            } catch (e: AccountException) {
                error = e.message?.takeIf { it.isNotBlank() }
            } finally {
                busy = false
            }
        }
    }

    fun submit() {
        when {
            creating && firstName.isBlank() -> error = "Enter your first name."
            email.isBlank() || !email.contains('@') -> error = "Enter your email address."
            password.length < 6 -> error = "Passwords have at least 6 characters."
            creating -> run { Graph.accounts.signUp(firstName, lastName, email, password) }
            else -> run { Graph.accounts.signIn(email, password) }
        }
    }

    Box(Modifier.fillMaxSize()) {
        AmbientBackground()
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 24.dp),
        ) {
            Spacer(Modifier.height(64.dp))
            Text("GlassPlay", style = GlassType.hero.copy(fontSize = GlassType.hero.fontSize * 1.3f), color = Ink)
            Text("Your films and shows, in one place.", style = GlassType.body, color = TextSecondary)
            Spacer(Modifier.height(40.dp))

            Column(Modifier.widthIn(max = 460.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TabStrip(
                    options = listOf("Sign in", "New account"),
                    selected = if (creating) 1 else 0,
                    onSelect = { creating = it == 1; error = null; notice = null },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                AnimatedVisibility(creating) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassTextField(firstName, { firstName = it }, "First name", leading = Icons.Rounded.Person, imeAction = ImeAction.Next, modifier = Modifier.weight(1f))
                        GlassTextField(lastName, { lastName = it }, "Last name", imeAction = ImeAction.Next, modifier = Modifier.weight(1f))
                    }
                }
                GlassTextField(
                    email, { email = it }, "Email",
                    leading = Icons.Rounded.Email,
                    imeAction = ImeAction.Next,
                    keyboardType = KeyboardType.Email,
                    modifier = Modifier.fillMaxWidth(),
                )
                GlassTextField(
                    password, { password = it }, "Password",
                    leading = Icons.Rounded.Lock,
                    imeAction = ImeAction.Go,
                    keyboardType = KeyboardType.Password,
                    secret = true,
                    onSubmit = { submit() },
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, style = GlassType.footnote, color = Danger) }
                notice?.let { Text(it, style = GlassType.footnote, color = TextSecondary) }

                Spacer(Modifier.height(4.dp))
                if (busy) {
                    SweepLine(Modifier.fillMaxWidth().padding(vertical = 24.dp))
                } else {
                    GlassButton(if (creating) "Create account" else "Sign in", onClick = { submit() }, primary = true, height = 54.dp, modifier = Modifier.fillMaxWidth())
                    GlassButton(
                        "Continue with Google",
                        icon = Icons.Rounded.AccountCircle,
                        onClick = { run { Graph.accounts.signInWithGoogle(context as Activity) } },
                        height = 54.dp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (!creating) {
                    Text(
                        "Forgot your password?",
                        style = GlassType.callout,
                        color = AccentInk,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .noRippleClick {
                                if (email.isBlank() || !email.contains('@')) {
                                    error = "Enter your email above, then tap this again."
                                } else {
                                    run {
                                        Graph.accounts.resetPassword(email)
                                        notice = "Check your email for a link to reset your password."
                                    }
                                }
                            }
                            .padding(vertical = 8.dp),
                    )
                }
            }
        }
    }
}
