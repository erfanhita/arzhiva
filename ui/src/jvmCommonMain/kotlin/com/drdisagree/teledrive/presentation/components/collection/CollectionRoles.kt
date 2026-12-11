package com.drdisagree.teledrive.presentation.components.collection

import androidx.compose.ui.semantics.SemanticsPropertyReceiver

expect fun SemanticsPropertyReceiver.collectionRole(name: String, grid: Boolean)

expect fun SemanticsPropertyReceiver.tileRole()
