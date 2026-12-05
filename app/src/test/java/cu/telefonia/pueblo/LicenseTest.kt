package cu.telefonia.pueblo

import cu.telefonia.licencia.Licencia
import org.junit.Assert.*
import org.junit.Test
import java.security.KeyPairGenerator

class LicenseTest {
    private val pair = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()

    @Test fun signedLicenseWorksOnlyOnItsDevice() {
        val code = Licencia.create(pair.private, "AB12-CD34-EF56", 25000)
        assertEquals(25000L, Licencia.read(code, "ab12cd34ef56", pair.public))
        assertNull(Licencia.read(code, "AB12-CD34-EF57", pair.public))
        assertNull(Licencia.read(code.replace(".25000.", ".0."), "AB12-CD34-EF56", pair.public))
        assertNull(Licencia.read("cualquier cosa", "AB12-CD34-EF56", pair.public))
    }

    @Test fun appRejectsForeignKeys() {
        assertNull(Licencia.read(Licencia.create(pair.private, "AA", 0), "AA"))
    }

    @Test fun trialLastsOneDay() {
        assertTrue(evaluate(1000 + DAY - 1, 1000, 1000, null).active)
        assertFalse(evaluate(1000 + DAY, 1000, 1000, null).active)
    }

    @Test fun clockAndExpiry() {
        assertFalse(evaluate(DAY, DAY, 3 * DAY, null).active)
        assertTrue(evaluate(10 * DAY, 0, 0, 10).active)
        assertFalse(evaluate(11 * DAY, 0, 0, 10).active)
        assertTrue(evaluate(99 * DAY, 0, 0, 0).active)
    }
}
