package ua.stozhar.feature.guides.ui

import ua.stozhar.core.model.GuideDomain

/**
 * Callbacks wired from [GuidesScreen] into [GuidesScreenContent].
 */
data class GuidesScreenActions(
    val onSearchQueryChange: (String) -> Unit,
    val onSelectDomain: (GuideDomain?) -> Unit,
    val onGuideClick: (String) -> Unit,
    val onRetry: () -> Unit,
    val onBack: () -> Unit,
)
