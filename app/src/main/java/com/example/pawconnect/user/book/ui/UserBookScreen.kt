package com.example.pawconnect.user.book.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.pawconnect.user.service.ui.UserServiceRoute

@Composable
fun UserBookScreen(
    modifier: Modifier = Modifier,
    onProfileClick: () -> Unit = {}
) {
    UserServiceRoute(
        onProfileClick = onProfileClick,
        showAppChrome = false
    )
}
