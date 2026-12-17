package at.vintagestory.modelcreator.ui.dialogs

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import at.vintagestory.modelcreator.ui.kit.Text
import at.vintagestory.modelcreator.ui.kit.button.Button
import at.vintagestory.modelcreator.ui.strings.UiStrings
import at.vintagestory.modelcreator.ui.theme.LocalEditorTypography
import at.vintagestory.modelcreator.ui.theme.LocalEditorUiColors

private const val DONATE_URL = "https://www.paypal.com/cgi-bin/webscr?cmd=_s-xclick&hosted_button_id=HVXLDWFN4MNA2"
private const val TWITTER_URL = "https://www.twitter.com/MrCraayfish"
private const val FACEBOOK_URL = "https://www.facebook.com/MrCrayfish"

/**
 * The Credits dialog naming the original author and opening the social links.
 *
 * @param Function onDismiss Called when the dialog closes.
 * @param Function onOpenUrl Called with a URL to open in the browser.
 * @param Modifier modifier The modifier applied to the dialog content.
 */
@Composable
fun CreditsDialog(onDismiss: () -> Unit, onOpenUrl: (String) -> Unit, modifier: Modifier = Modifier) {
	val colors = LocalEditorUiColors.current
	val typography = LocalEditorTypography.current

	DialogSurface(
		title = UiStrings.dialogCreditsTitle,
		onDismiss = onDismiss,
		modifier = modifier,
		scrollable = true,
	) {
		Text(text = UiStrings.dialogCreditsHeading, style = typography.titleMedium, color = colors.text)
		Text(text = UiStrings.dialogCreditsSubheading, style = typography.bodySmall, color = colors.textMuted)
		Spacer(Modifier.width(4.dp))
		Text(text = UiStrings.dialogCreditsBody, style = typography.bodyMedium, color = colors.text)
		Spacer(Modifier.width(4.dp))

		DialogButtonRow {
			Button(label = UiStrings.dialogCreditsDonate, onClick = { onOpenUrl(DONATE_URL) })
			Spacer(Modifier.width(4.dp))
			Button(label = UiStrings.dialogCreditsTwitter, onClick = { onOpenUrl(TWITTER_URL) }, primary = false)
			Spacer(Modifier.width(4.dp))
			Button(label = UiStrings.dialogCreditsFacebook, onClick = { onOpenUrl(FACEBOOK_URL) }, primary = false)
			Spacer(Modifier.width(4.dp))
			Button(label = UiStrings.dialogClose, onClick = onDismiss, primary = false)
		}
	}
}