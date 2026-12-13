package jukebox.cli

import kotlin.test.Test
import kotlin.test.fail

class QualityGateDemoTest {
    @Test
    fun `quality gate rejects a failing test`() {
        fail("Intentional failure to demonstrate the quality gate for issue #11.")
    }
}
