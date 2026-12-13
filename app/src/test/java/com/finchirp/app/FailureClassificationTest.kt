package com.finchirp.app

import com.finchirp.app.data.isPermanentFailure
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FailureClassificationTest {
    @Test fun serverRefusalsAreTerminal() {
        assertTrue(isPermanentFailure(400))
        assertTrue(isPermanentFailure(403)) // RLS: not a member any more
        assertTrue(isPermanentFailure(409)) // FK: room no longer exists
    }

    @Test fun transientFailuresAreRetried() {
        assertFalse(isPermanentFailure(401)) // token refresh will fix it
        assertFalse(isPermanentFailure(408))
        assertFalse(isPermanentFailure(429))
        assertFalse(isPermanentFailure(500))
        assertFalse(isPermanentFailure(503))
    }
}
