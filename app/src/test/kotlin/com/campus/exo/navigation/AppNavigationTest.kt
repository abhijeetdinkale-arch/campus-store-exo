package com.campus.exo.navigation

import com.campus.exo.core.domain.model.AuthState
import com.campus.exo.core.domain.model.Profile
import com.campus.exo.core.domain.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppNavigationTest {

    @Test
    fun resolveInitialDestination_startsAtLoginWhenUnauthenticated_andHomeWhenAuthenticated() {
        assertEquals(LoginKey, resolveInitialDestination(AuthState.Unauthenticated))
        assertEquals(OnboardingKey, resolveInitialDestination(AuthState.NeedsOnboarding("u1", "a@b.com")))
        assertEquals(
            HomeKey,
            resolveInitialDestination(
                AuthState.Authenticated(
                    Profile(id = "u1", campusId = "vit", role = UserRole.STUDENT, fullName = "Ratul"),
                ),
            ),
        )
    }

    @Test
    fun topLevelNavBarVisibility_showsOnlyOnMainTabs() {
        assertTrue(shouldShowBottomBar(HomeKey))
        assertTrue(shouldShowBottomBar(SavedKey))
        assertTrue(shouldShowBottomBar(InboxKey))
        assertTrue(shouldShowBottomBar(ProfileKey))

        assertFalse(shouldShowBottomBar(LoginKey))
        assertFalse(shouldShowBottomBar(OnboardingKey))
        assertFalse(shouldShowBottomBar(CreateListingKey()))
        assertFalse(shouldShowBottomBar(ListingDetailKey("l1")))
        assertFalse(shouldShowBottomBar(ChatThreadKey("c1")))
        assertFalse(shouldShowBottomBar(AdminQueueKey))
    }
}
