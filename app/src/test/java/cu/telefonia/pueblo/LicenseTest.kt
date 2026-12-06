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

    @Test fun ultimateLevelIsSignedAndCannotBeForged() {
        val free = Licencia.create(pair.private, "AB12-CD34-EF56", 25000)
        val paid = Licencia.create(pair.private, "AB12-CD34-EF56", 0, ultimate = true)
        assertFalse(Licencia.info(free, "AB12CD34EF56", pair.public)!!.ultimate)
        assertTrue(Licencia.info(paid, "AB12CD34EF56", pair.public)!!.ultimate)
        // Cambiar CM1 por CM2 para subir de nivel invalida la firma
        assertNull(Licencia.info(free.replace("CM1", "CM2"), "AB12CD34EF56", pair.public))
        assertNull(Licencia.info(paid.replace("CM2", "CM1"), "AB12CD34EF56", pair.public))
    }

    @Test fun levelsAppearInState() {
        assertTrue(evaluate(10 * DAY, 0, 0, 20, false).licensed)
        assertFalse(evaluate(10 * DAY, 0, 0, 20, false).ultimate)
        assertTrue(evaluate(99 * DAY, 0, 0, 0, true).ultimate)
    }
}
