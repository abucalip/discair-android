package app.discair.ui.discover

import app.discair.model.GetState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InboxSongButtonTest {
    @Test fun availableAndDismissedTracksOfferTheAlbumCloud() {
        assertEquals(GetState.Idle, inboxSongButtonState(null, null, false, true, false))
        assertEquals(GetState.Idle, inboxSongButtonState("dismissed", null, false, false, true))
    }

    @Test fun acceptedAndPendingRequestsPreventDuplicateTaps() {
        assertEquals(GetState.Pending, inboxSongButtonState(null, null, true, true, false))
        for (status in listOf("queued", "downloading", "imported", "owned")) {
            assertEquals(GetState.Requested(status), inboxSongButtonState(status, status, false, false, false))
        }
    }

    @Test fun onlyRetryableFailuresOfferTheRetryControl() {
        assertEquals(GetState.Failed("No matches"), inboxSongButtonState("no_matches", "No matches", false, false, true))
        assertNull(inboxSongButtonState("identity_conflict", "Conflict", false, false, false))
        assertNull(inboxSongButtonState(null, null, false, false, false))
    }
}
