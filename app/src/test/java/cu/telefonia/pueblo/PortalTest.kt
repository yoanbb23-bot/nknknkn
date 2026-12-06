package cu.telefonia.pueblo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

// Pruebas con un portal simulado
class PortalTest {
    private val page = """<form action="https://secure.etecsa.net:8443//LoginServlet" method="post">
        <input type="hidden" name="wlanuserip" value="10.0.0.2"/>
        <input type='hidden' name='CSRFHW' value='abc'>
        <input type="text" name="username"></form>"""

    private fun fake(vararg replies: Response, sent: MutableList<Pair<String, String?>> = mutableListOf()): Portal {
        val queue = replies.toMutableList()
        return Portal { url, form -> sent.add(url to form); queue.removeAt(0) }
    }

    @Test fun completesUser() {
        assertEquals("ana@nauta.com.cu", fullUser(" Ana "))
        assertEquals("ana@nauta.co.cu", fullUser("ana@nauta.co.cu"))
    }

    @Test fun logsIn() {
        val sent = mutableListOf<Pair<String, String?>>()
        val s = fake(
            Response(200, null, page),
            Response(302, "/online.do", ""),
            Response(200, null, "x = 'ATTRIBUTE_UUID=F00D&CSRFHW=abc'"),
            sent = sent
        ).login("ana@nauta.com.cu", "a&b")
        assertEquals("F00D", s.uuid)
        assertEquals("10.0.0.2", s.userIp)
        assertEquals("wlanuserip=10.0.0.2&CSRFHW=abc&username=ana%40nauta.com.cu&password=a%26b", sent[1].second)
    }

    @Test fun retriesTheFormAfterLoggingOut() {
        val queue = mutableListOf(
            Response(200, null, "sesión cerrada"),
            Response(200, null, page),
            Response(200, null, "ATTRIBUTE_UUID=BEEF")
        )
        val portal = Portal { _, _ -> queue.removeAt(0) }
        portal.pause = {}
        val s = portal.login("a", "b")
        assertEquals("BEEF", s.uuid)
    }

    @Test fun showsPortalError() {
        val portal = fake(Response(200, null, page), Response(200, null, """<script>alert("Clave incorrecta");</script>"""))
        val error = assertThrows(PortalError::class.java) { portal.login("a", "b") }
        assertEquals("Clave incorrecta", error.message)
    }

    @Test fun neverLeavesThePortal() {
        val portal = fake(Response(200, null, page), Response(307, "https://example.com/", ""))
        assertThrows(PortalError::class.java) { portal.login("a", "b") }
    }

    @Test fun readsTimeAndLogsOut() {
        val s = Session("a", "b", "c", "d")
        assertEquals("12:30:00", fake(Response(200, null, "12:30:00\n")).timeLeft(s))
        fake(Response(200, null, "logoutcallback('SUCCESS');")).logout(s)
        assertThrows(PortalError::class.java) { fake(Response(200, null, "FAILURE")).logout(s) }
    }
}
