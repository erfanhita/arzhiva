package com.arzhiva.presentation.support

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arzhiva.presentation.designsystem.ArzhivaBadgeChip
import com.arzhiva.presentation.designsystem.ArzhivaGlassDialog
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.filled.Check
import com.arzhiva.presentation.designsystem.icons.filled.ContentCopy
import com.arzhiva.presentation.designsystem.icons.filled.Favorite
import com.arzhiva.presentation.designsystem.icons.filled.Star
import com.arzhiva.presentation.designsystem.icons.filled.Warning
import com.arzhiva.presentation.platform.system.CoffeePurchaseOutcome
import com.arzhiva.presentation.platform.system.CoffeeTier
import com.arzhiva.presentation.platform.system.StoreSupportActions
import com.arzhiva.presentation.settings.SUPPORT_USDT_BEP20_ADDRESS
import com.arzhiva.resources.Res
import com.arzhiva.resources.about_copied
import com.arzhiva.resources.about_support_address_label
import com.arzhiva.resources.about_support_asset
import com.arzhiva.resources.about_support_close
import com.arzhiva.resources.about_support_copy_address
import com.arzhiva.resources.about_support_direct_note
import com.arzhiva.resources.about_support_network
import com.arzhiva.resources.about_support_qr_description
import com.arzhiva.resources.about_support_standard
import com.arzhiva.resources.about_support_warning
import com.arzhiva.resources.home_supporter_pill
import com.arzhiva.resources.support_again_btn
import com.arzhiva.resources.support_back_home
import com.arzhiva.resources.support_badge_unlocked_label
import com.arzhiva.resources.support_pill_badge
import com.arzhiva.resources.support_pill_free
import com.arzhiva.resources.support_pill_no_ads
import com.arzhiva.resources.support_sheet_body
import com.arzhiva.resources.support_sheet_title
import com.arzhiva.resources.support_store_footer
import com.arzhiva.resources.support_thanks_body
import com.arzhiva.resources.support_thanks_title
import com.arzhiva.resources.support_tier_popular
import com.arzhiva.resources.usdt_bep20_qr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Celebratory, high-craft Support & Thank-You dialog launched from Home top bar and About.
 * - Explains clearly that ARZHIVA is 100% free and ad-free.
 * - Offers store IAP tiers on Myket/Bazaar flavors (or USDT BEP20 on direct/Desktop).
 * - Transitions smoothly into a Thank-You & unlocked Supporter Reward Badge view after payment
 *   (or immediately when a supporter taps their Home top-bar reward badge).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SupportArzhivaDialog(
    storeSupportActions: StoreSupportActions,
    isPersian: Boolean,
    hasSupported: Boolean,
    onSupporterUnlocked: () -> Unit,
    onDismiss: () -> Unit,
    startOnThanksIfSupported: Boolean = true
) {
    val palette = LocalArzhivaPalette.current
    val scope = rememberCoroutineScope()
    val livePrices by storeSupportActions.livePrices.collectAsStateWithLifecycle()
    val storeLabel = if (isPersian) storeSupportActions.storeNameFa else storeSupportActions.storeNameEn
    var showThanks by remember(hasSupported, startOnThanksIfSupported) {
        mutableStateOf(hasSupported && startOnThanksIfSupported)
    }
    var purchasingSku by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val dialogTitle = stringResource(
        if (showThanks) Res.string.support_thanks_title else Res.string.support_sheet_title
    )

    ArzhivaGlassDialog(
        onDismissRequest = { if (purchasingSku == null) onDismiss() },
        title = dialogTitle,
        maxWidth = 480.dp,
        actions = {
            if (showThanks) {
                if (storeSupportActions.supportsStoreIabTipJar) {
                    ArzhivaSecondaryButton(
                        text = stringResource(Res.string.support_again_btn),
                        onClick = { showThanks = false }
                    )
                }
                ArzhivaPrimaryButton(
                    text = stringResource(Res.string.support_back_home),
                    icon = Icons.Filled.Check,
                    onClick = onDismiss
                )
            } else {
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.about_support_close),
                    enabled = purchasingSku == null,
                    onClick = onDismiss
                )
            }
        }
    ) {
        AnimatedContent(
            targetState = showThanks,
            transitionSpec = {
                (fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                    scaleIn(initialScale = 0.96f, animationSpec = tween(260, easing = FastOutSlowInEasing)))
                    .togetherWith(fadeOut(tween(180)))
            },
            label = "supportDialogContent"
        ) { isThanksView ->
            if (isThanksView) {
                SupportThankYouView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 500.dp)
                        .verticalScroll(rememberScrollState())
                )
            } else {
                SupportOfferView(
                    storeSupportActions = storeSupportActions,
                    storeLabel = storeLabel,
                    isPersian = isPersian,
                    livePrices = livePrices,
                    purchasingSku = purchasingSku,
                    errorMessage = errorMessage,
                    onPurchase = { sku ->
                        purchasingSku = sku
                        errorMessage = null
                        scope.launch {
                            when (val outcome = storeSupportActions.purchaseCoffee(sku)) {
                                is CoffeePurchaseOutcome.Success -> {
                                    onSupporterUnlocked()
                                    showThanks = true
                                }
                                CoffeePurchaseOutcome.Canceled -> Unit
                                is CoffeePurchaseOutcome.Error -> {
                                    errorMessage = outcome.message
                                }
                            }
                            purchasingSku = null
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 580.dp)
                        .verticalScroll(rememberScrollState())
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SupportOfferView(
    storeSupportActions: StoreSupportActions,
    storeLabel: String,
    isPersian: Boolean,
    livePrices: Map<String, String>,
    purchasingSku: String?,
    errorMessage: String?,
    onPurchase: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    val crestScale = remember { Animatable(0.85f) }
    LaunchedEffect(Unit) {
        crestScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
    ) {
        // Warm amber-gold crest
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(54.dp)
                .graphicsLayer {
                    scaleX = crestScale.value
                    scaleY = crestScale.value
                }
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            palette.vaultAmber.copy(alpha = 0.28f),
                            palette.vaultAmber.copy(alpha = 0.08f)
                        )
                    )
                )
                .border(1.dp, palette.vaultAmber.copy(alpha = 0.55f), CircleShape)
        ) {
            Icon(
                imageVector = Icons.Filled.Favorite,
                contentDescription = null,
                tint = palette.vaultAmber,
                modifier = Modifier.size(30.dp)
            )
        }

        Text(
            text = stringResource(Res.string.support_sheet_body),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            ArzhivaBadgeChip(text = stringResource(Res.string.support_pill_free), tone = ArzhivaTone.SUCCESS)
            ArzhivaBadgeChip(text = stringResource(Res.string.support_pill_no_ads), tone = ArzhivaTone.TEAL)
            if (storeSupportActions.supportsStoreIabTipJar) {
                ArzhivaBadgeChip(text = stringResource(Res.string.support_pill_badge), tone = ArzhivaTone.AMBER)
            }
        }

        if (storeSupportActions.supportsStoreIabTipJar) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                CoffeeTier.DEFAULT_TIERS.forEach { tier ->
                    val title = if (isPersian) tier.titleFa else tier.titleEn
                    val subtitle = if (isPersian) tier.subtitleFa else tier.subtitleEn
                    val rawPrice = livePrices[tier.productId]
                        ?: if (isPersian) tier.fallbackPriceFa else tier.fallbackPriceEn
                    val priceLabel = normalizeToWesternDigits(rawPrice)
                    val isPopular = tier.productId == CoffeeTier.SKU_MEDIUM
                    val isBusy = purchasingSku == tier.productId

                    ArzhivaGlassSurface(
                        variant = if (isPopular) ArzhivaGlassVariant.TINTED else ArzhivaGlassVariant.ELEVATED,
                        shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl),
                        accentBorder = isPopular,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isPopular) {
                                    ArzhivaBadgeChip(
                                        text = stringResource(Res.string.support_tier_popular),
                                        tone = ArzhivaTone.AMBER
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                ArzhivaPrimaryButton(
                                    text = priceLabel,
                                    loading = isBusy,
                                    enabled = purchasingSku == null,
                                    onClick = { onPurchase(tier.productId) }
                                )
                            }
                        }
                    }
                }
            }

            errorMessage?.let { msg ->
                ArzhivaGlassSurface(
                    variant = ArzhivaGlassVariant.DANGER_TINTED,
                    shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.statusDanger,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Text(
                text = stringResource(Res.string.support_store_footer, storeLabel),
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            DirectUsdtSupportBlock()
        }
    }
}

@Composable
private fun SupportThankYouView(
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    val badgeScale = remember { Animatable(0.8f) }
    LaunchedEffect(Unit) {
        badgeScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.padding(vertical = 8.dp)
    ) {
        // Golden celebration crest
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(84.dp)
                .graphicsLayer {
                    scaleX = badgeScale.value
                    scaleY = badgeScale.value
                }
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            palette.vaultAmber.copy(alpha = 0.34f),
                            palette.accentPrimary.copy(alpha = 0.10f)
                        )
                    )
                )
                .border(1.5.dp, palette.vaultAmber.copy(alpha = 0.7f), CircleShape)
        ) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = null,
                tint = palette.vaultAmber,
                modifier = Modifier.size(40.dp)
            )
        }

        // Reward Badge showcase card
        ArzhivaGlassSurface(
            variant = ArzhivaGlassVariant.TINTED,
            shape = RoundedCornerShape(16.dp),
            accentBorder = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    text = stringResource(Res.string.support_badge_unlocked_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.vaultAmber,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.vaultAmber.copy(alpha = 0.16f))
                        .border(1.dp, palette.vaultAmber.copy(alpha = 0.6f), CircleShape)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = palette.vaultAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(Res.string.home_supporter_pill),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                }
            }
        }

        Text(
            text = stringResource(Res.string.support_thanks_body),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DirectUsdtSupportBlock() {
    val palette = LocalArzhivaPalette.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var copiedAddress by remember { mutableStateOf(false) }

    LaunchedEffect(copiedAddress) {
        if (copiedAddress) {
            delay(2_000)
            copiedAddress = false
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            ArzhivaBadgeChip(text = stringResource(Res.string.about_support_asset), tone = ArzhivaTone.TEAL, forceLtrText = true)
            ArzhivaBadgeChip(text = stringResource(Res.string.about_support_network), tone = ArzhivaTone.AMBER, forceLtrText = true)
            ArzhivaBadgeChip(text = stringResource(Res.string.about_support_standard), tone = ArzhivaTone.COBALT, forceLtrText = true)
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .widthIn(max = 156.dp)
                .fillMaxWidth(0.55f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White)
                .padding(8.dp)
        ) {
            Image(
                painter = painterResource(Res.drawable.usdt_bep20_qr),
                contentDescription = stringResource(Res.string.about_support_qr_description),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        ArzhivaGlassSurface(
            variant = ArzhivaGlassVariant.ELEVATED,
            shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Text(
                    text = stringResource(Res.string.about_support_address_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkTertiary
                )
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    SelectionContainer {
                        Text(
                            text = SUPPORT_USDT_BEP20_ADDRESS,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium
                            ),
                            color = palette.inkPrimary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                ArzhivaPrimaryButton(
                    text = stringResource(
                        if (copiedAddress) Res.string.about_copied
                        else Res.string.about_support_copy_address
                    ),
                    icon = if (copiedAddress) Icons.Filled.Check else Icons.Filled.ContentCopy,
                    onClick = {
                        clipboard.setText(AnnotatedString(SUPPORT_USDT_BEP20_ADDRESS))
                        copiedAddress = true
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        ArzhivaGlassSurface(
            variant = ArzhivaGlassVariant.DANGER_TINTED,
            shape = RoundedCornerShape(ArzhivaSpacing.RadiusControl),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = palette.statusDanger,
                    modifier = Modifier.padding(top = 2.dp).size(18.dp)
                )
                Text(
                    text = stringResource(Res.string.about_support_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.statusDanger,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Text(
            text = stringResource(Res.string.about_support_direct_note),
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun normalizeToWesternDigits(raw: String): String = buildString(raw.length) {
    for (ch in raw) {
        when (ch) {
            in '\u06F0'..'\u06F9' -> append(('0'.code + (ch.code - '\u06F0'.code)).toChar())
            in '\u0660'..'\u0669' -> append(('0'.code + (ch.code - '\u0660'.code)).toChar())
            else -> append(ch)
        }
    }
}
