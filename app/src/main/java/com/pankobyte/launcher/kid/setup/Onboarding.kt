package com.pankobyte.launcher.kid.setup

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.pankobyte.launcher.LauncherViewModel
import com.pankobyte.launcher.Onboard
import com.pankobyte.launcher.R
import com.pankobyte.launcher.core.perms.GuardChecks
import com.pankobyte.launcher.core.perms.Perms
import com.pankobyte.launcher.core.theme.DisplayFont
import com.pankobyte.launcher.core.theme.LineIcons
import com.pankobyte.launcher.core.theme.ParentColors
import com.pankobyte.launcher.core.ui.FlowHeader
import com.pankobyte.launcher.core.ui.IconBadge
import com.pankobyte.launcher.core.ui.OutlineButton
import com.pankobyte.launcher.core.ui.ParentBody
import com.pankobyte.launcher.core.ui.ParentCard
import com.pankobyte.launcher.core.ui.ParentScreen
import com.pankobyte.launcher.core.ui.ParentTitle
import com.pankobyte.launcher.core.ui.PrimaryButton
import com.pankobyte.launcher.core.ui.rememberSettingsLauncher
import com.pankobyte.launcher.kid.pin.PinCreateScreen

/**
 * First-run setup: demonstrate the space, choose apps and time, enable protection, then set the PIN.
 * Creating the PIN ends it. Back steps to the screen before, and closes the app on the first one.
 * Steps slide in from the side they come from, so forward and back feel different.
 */
@Composable
fun OnboardingFlow(vm: LauncherViewModel, step: Int, onFinish: () -> Unit) {
    val context = LocalContext.current
    // Once app protection is on, its step has nothing left to do and is passed over both ways.
    fun guardOn() = GuardChecks.read(context).accessibility
    val back: () -> Unit = {
        when {
            step == Onboard.WELCOME -> onFinish()
            step == Onboard.PIN && guardOn() -> vm.setOnboardingStep(Onboard.TIME)
            else -> vm.setOnboardingStep(Onboard.previous(step))
        }
    }
    BackHandler(onBack = back)
    AnimatedContent(
        targetState = step,
        transitionSpec = {
            val direction = if (Onboard.position(targetState) > Onboard.position(initialState)) 1 else -1
            (slideInHorizontally(tween(260)) { direction * it / 5 } + fadeIn(tween(260))) togetherWith
                (slideOutHorizontally(tween(160)) { -direction * it / 5 } + fadeOut(tween(160)))
        },
        label = "setupStep",
    ) { shown ->
        when (shown) {
            Onboard.WELCOME -> WelcomeScreen(onNext = { vm.setOnboardingStep(Onboard.APPS) })
            Onboard.GUARD -> GuardScreen(vm, step = shown, onBack = back, onDone = { vm.setOnboardingStep(Onboard.PIN) })
            Onboard.APPS -> AppPickerScreen(vm, step = shown, onBack = back, onDone = { vm.setOnboardingStep(Onboard.TIME) })
            Onboard.TIME -> TimeScreen(vm, step = shown, onBack = back, onDone = { vm.setOnboardingStep(if (guardOn()) Onboard.PIN else Onboard.GUARD) })
            else -> PinCreateScreen(vm, change = false, onCancel = back, step = Onboard.PIN)
        }
    }
}

/** One short promise and a looping illustration of the app boundary. */
@Composable
private fun WelcomeScreen(onNext: () -> Unit) {
    ParentScreen {
        // No scrolling here: the picture takes whatever height the words leave it.
        Column(Modifier.weight(1f)) {
            Row(Modifier.padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                SpaceMark()
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.app_name), color = ParentColors.ink, fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = (-0.2).sp)
            }
            Spacer(Modifier.height(32.dp))
            ParentTitle(stringResource(R.string.welcome_title), large = true)
            Spacer(Modifier.height(24.dp))
            WelcomeIllustration(Modifier.fillMaxWidth().weight(1f))
            Spacer(Modifier.height(16.dp))
        }
        PrimaryButton(stringResource(R.string.welcome_start), onNext)
        Spacer(Modifier.height(16.dp))
    }
}

/**
 * The one permission Kid mode cannot run without: the Accessibility service that keeps a child
 * inside the approved apps. A visual guide, then a disclosure dialog with Agree and Decline,
 * come before Android's settings open. With [step] set it is part of first-run
 * setup; without, it is opened from the home screen or Settings.
 */
@Composable
fun GuardScreen(vm: LauncherViewModel, step: Int?, onBack: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val openSettings = rememberSettingsLauncher()
    val on = remember(vm.resumeTick) { GuardChecks.read(context) }.accessibility
    // Switched on in Android's list but not running: it needs switching off and on again.
    val stuck = !on && remember(vm.resumeTick) { Perms.isAccessibilityOn(context) }

    // During setup, coming back from Android with protection on goes straight to the next step.
    val moveOn by rememberUpdatedState(onDone)
    LaunchedEffect(on) { if (on && step != null) moveOn() }
    var showConsent by rememberSaveable { mutableStateOf(false) }
    if (showConsent) {
        GuardConsentDialog(
            onAgree = {
                showConsent = false
                vm.agreeToDisclosure()
                openSettings(Perms.accessibilityIntent())
            },
            onDecline = { showConsent = false },
        )
    }

    ParentScreen {
        FlowHeader(onBack = onBack, step = step, totalSteps = Onboard.COUNT)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            ParentTitle(stringResource(R.string.guard_title))
            Spacer(Modifier.height(8.dp))
            ParentBody(stringResource(R.string.guard_body))
            Spacer(Modifier.height(16.dp))
            if (on) {
                ParentCard(background = ParentColors.greenBg, border = ParentColors.green, padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(LineIcons.Check, background = ParentColors.green, tint = ParentColors.onInk)
                        Spacer(Modifier.width(14.dp))
                        Text(
                            stringResource(R.string.guard_on_title),
                            color = ParentColors.ink,
                            fontFamily = DisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            if (!on) {
                ProtectionGuide(enabled = false)
            }
            if (stuck) {
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.guard_stuck),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ParentColors.warnBg)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    color = ParentColors.ink,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
            }
            Spacer(Modifier.height(16.dp))
        }
        if (on) {
            PrimaryButton(stringResource(if (step != null) R.string.guard_continue else R.string.action_done), onDone)
            Spacer(Modifier.height(16.dp))
        } else {
            // Opens the disclosure only. Consent is given inside it, never by this button.
            PrimaryButton(stringResource(R.string.guard_review), { showConsent = true })
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * Google Play prominent disclosure for the Accessibility service, shown before Android's settings
 * open: the reason, what the service does, what it never does, and a consent question with two
 * buttons. Only Agree counts as consent. Decline, Back and the system back gesture just close it;
 * tapping outside does nothing, so the parent has to pick one of the two buttons. Every line here
 * must stay true to KidGuardAccessibilityService and kid_guard_service.xml (no window content,
 * no internet).
 */
@Composable
private fun GuardConsentDialog(onAgree: () -> Unit, onDecline: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDecline,
        properties = DialogProperties(dismissOnClickOutside = false),
        containerColor = ParentColors.surface,
        title = {
            Text(stringResource(R.string.guard_why_title), color = ParentColors.ink, fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.guard_why_reason), color = ParentColors.ink, fontSize = 15.sp, lineHeight = 21.sp)
                Spacer(Modifier.height(18.dp))
                WhySection(
                    heading = stringResource(R.string.guard_why_does),
                    icon = LineIcons.Check,
                    badge = ParentColors.greenBg,
                    tint = ParentColors.green,
                    lines = listOf(
                        stringResource(R.string.guard_why_does_1),
                        stringResource(R.string.guard_why_does_2),
                        stringResource(R.string.guard_why_does_3),
                    ),
                )
                Spacer(Modifier.height(18.dp))
                WhySection(
                    heading = stringResource(R.string.guard_why_never),
                    icon = LineIcons.Close,
                    badge = ParentColors.errorBg,
                    tint = ParentColors.error,
                    lines = listOf(
                        stringResource(R.string.guard_why_never_1),
                        stringResource(R.string.guard_why_never_2),
                        stringResource(R.string.guard_why_never_3),
                        stringResource(R.string.guard_why_never_4),
                    ),
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    stringResource(R.string.guard_consent),
                    color = ParentColors.ink,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        // Two full-width buttons, one per choice, as Play requires (a single OK is not consent).
        confirmButton = {
            Column(Modifier.fillMaxWidth()) {
                PrimaryButton(stringResource(R.string.guard_agree), onAgree)
                Spacer(Modifier.height(10.dp))
                OutlineButton(stringResource(R.string.guard_decline), onDecline, Modifier.fillMaxWidth().height(52.dp))
            }
        },
    )
}

@Composable
private fun WhySection(heading: String, icon: ImageVector, badge: Color, tint: Color, lines: List<String>) {
    Text(
        heading,
        modifier = Modifier.semantics { heading() },
        color = ParentColors.ink,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
    )
    lines.forEach { line ->
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Top) {
            IconBadge(icon, size = 24.dp, background = badge, tint = tint)
            Spacer(Modifier.width(10.dp))
            Text(line, modifier = Modifier.padding(top = 2.dp), color = ParentColors.ink, fontSize = 15.sp, lineHeight = 20.sp)
        }
    }
}
