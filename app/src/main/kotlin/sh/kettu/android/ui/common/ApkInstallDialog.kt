package sh.kettu.android.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogDefaults
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.system.ApkInstallController
import sh.kettu.android.system.ApkInstallState
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.LocalLanguageVersion
import sh.kettu.android.theme.Palette

/**
 * Global native COUI-Kit dialog host for user-initiated installation of downloaded remote `.apk` files:
 * - Presents explicit Install / Share actions when triggered from file browsers without an inline viewer.
 * - Guides the user to Android's unknown-sources install permission settings and resumes seamlessly.
 * - Surfaces actionable error feedback when validation or the system package installer fails.
 */
@Composable
fun ApkInstallDialogHost(apkInstaller: ApkInstallController) {
    val _lang = LocalLanguageVersion.current
    val state by apkInstaller.state.collectAsState()
    val s = state
    if (s is ApkInstallState.Idle) return

    val colors = Palette.colors
    val primaryColors = CouiDialogDefaults.primaryActionColors(colors.control)

    val actions: List<List<CouiDialogAction>> = when (s) {
        is ApkInstallState.ReadyAction -> listOf(
            listOf(
                CouiDialogAction(
                    text = KettuStrings.t("Install app"),
                    onClick = { apkInstaller.installCurrent() },
                    style = CouiButtonStyle.Primary,
                    colors = primaryColors,
                ),
            ),
            listOf(
                CouiDialogAction(
                    text = KettuStrings.t("Share"),
                    onClick = { apkInstaller.shareCurrent() },
                    style = CouiButtonStyle.Secondary,
                ),
                CouiDialogAction(
                    text = KettuStrings.t("Cancel"),
                    onClick = { apkInstaller.dismiss() },
                    style = CouiButtonStyle.Secondary,
                ),
            ),
        )

        is ApkInstallState.NeedsInstallPermission -> listOf(
            listOf(
                CouiDialogAction(
                    text = KettuStrings.t("Open Settings"),
                    onClick = { apkInstaller.openPermissionSettings() },
                    style = CouiButtonStyle.Primary,
                    colors = primaryColors,
                ),
            ),
            listOf(
                CouiDialogAction(
                    text = KettuStrings.t("Share"),
                    onClick = { apkInstaller.shareCurrent() },
                    style = CouiButtonStyle.Secondary,
                ),
                CouiDialogAction(
                    text = KettuStrings.t("Not now"),
                    onClick = { apkInstaller.dismiss() },
                    style = CouiButtonStyle.Secondary,
                ),
            ),
        )

        is ApkInstallState.Failed -> if (s.apkFile != null) {
            listOf(
                listOf(
                    CouiDialogAction(
                        text = KettuStrings.t("Share"),
                        onClick = { apkInstaller.shareCurrent() },
                        style = CouiButtonStyle.Secondary,
                    ),
                    CouiDialogAction(
                        text = KettuStrings.t("Close"),
                        onClick = { apkInstaller.dismiss() },
                        style = CouiButtonStyle.Primary,
                        colors = primaryColors,
                    ),
                ),
            )
        } else {
            listOf(
                listOf(
                    CouiDialogAction(
                        text = KettuStrings.t("Close"),
                        onClick = { apkInstaller.dismiss() },
                        style = CouiButtonStyle.Primary,
                        colors = primaryColors,
                    ),
                ),
            )
        }

        ApkInstallState.Idle -> return
    }

    KettuCouiActionDialog(
        onDismissRequest = { apkInstaller.dismiss() },
        actions = actions,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (s) {
                is ApkInstallState.ReadyAction -> {
                    ApkInstallDialogHeader(
                        icon = KettuIcon.Package,
                        iconTint = colors.primaryInk,
                        iconBg = colors.primaryBg,
                        title = KettuStrings.t("Install app"),
                        subtitle = buildApkSubtitle(s.displayName, s.sizeBytes),
                    )
                    Text(
                        modifier = Modifier.padding(horizontal = 4.dp),
                        text = KettuStrings.t(
                            "Install this APK using Android’s system package installer, or share the file with another app.",
                        ),
                        style = KettuType.facts.copy(lineHeight = 19.sp),
                        color = colors.ink2,
                    )
                }

                is ApkInstallState.NeedsInstallPermission -> {
                    ApkInstallDialogHeader(
                        icon = KettuIcon.Shield,
                        iconTint = colors.primaryInk,
                        iconBg = colors.primaryBg,
                        title = KettuStrings.t("Allow app installs"),
                        subtitle = buildApkSubtitle(s.displayName, s.sizeBytes),
                    )
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.primaryBg)
                            .padding(14.dp),
                    ) {
                        KettuIconView(icon = KettuIcon.Shield, size = 18.dp, tint = colors.primaryInk)
                        Text(
                            text = KettuStrings.t(
                                "Allow installs from Kettu in Android Settings, then return here to continue installing without downloading again.",
                            ),
                            style = KettuType.facts.copy(lineHeight = 19.sp),
                            color = colors.ink,
                        )
                    }
                    if (!s.settingsLaunchError.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.dangerTint)
                                .border(0.5.dp, colors.dangerBorder, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                        ) {
                            KettuIconView(icon = KettuIcon.AlertCircle, size = 18.dp, tint = colors.dangerStrong)
                            SelectionContainer(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = s.settingsLaunchError,
                                    style = KettuType.facts,
                                    color = colors.dangerStrong,
                                )
                            }
                        }
                    }
                }

                is ApkInstallState.Failed -> {
                    ApkInstallDialogHeader(
                        icon = KettuIcon.AlertCircle,
                        iconTint = colors.dangerStrong,
                        iconBg = colors.dangerTint,
                        title = KettuStrings.t("Unable to install app"),
                        subtitle = s.displayName,
                    )
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.dangerTint)
                            .border(0.5.dp, colors.dangerBorder, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                    ) {
                        KettuIconView(icon = KettuIcon.AlertCircle, size = 18.dp, tint = colors.dangerStrong)
                        SelectionContainer(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.message,
                                style = KettuType.facts,
                                color = colors.dangerStrong,
                            )
                        }
                    }
                }

                ApkInstallState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun ApkInstallDialogHeader(
    icon: KettuIcon,
    iconTint: androidx.compose.ui.graphics.Color,
    iconBg: androidx.compose.ui.graphics.Color,
    title: String,
    subtitle: String,
) {
    val colors = Palette.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            KettuIconView(icon = icon, size = 20.dp, tint = iconTint)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = KettuType.navTitle.copy(fontSize = 17.sp),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = KettuType.facts,
                    color = colors.ink3,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun buildApkSubtitle(displayName: String, sizeBytes: Long): String {
    val sizeText = formatApkSize(sizeBytes)
    return if (sizeText.isNotBlank()) "$displayName · $sizeText" else displayName
}
