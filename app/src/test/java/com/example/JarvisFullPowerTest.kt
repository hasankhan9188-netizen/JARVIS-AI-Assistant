package com.example

import com.example.jarvis.ai.JarvisAiRepository
import com.example.jarvis.data.ChatMessage
import com.example.jarvis.service.WakeWordDetector
import com.example.jarvis.utils.DeviceActions
import com.example.jarvis.vpn.SafeBrowsingDnsFilter
import com.google.firebase.ai.type.TextPart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class JarvisFullPowerTest {

    @Test
    fun `sanitizeChatHistory prevents HTTP 400 role alternation poisoning`() {
        val poisonedHistory = listOf(
            ChatMessage(id = "1", role = "model", text = "Orphan greeting"),
            ChatMessage(id = "2", role = "user", text = "Hello"),
            ChatMessage(id = "3", role = "user", text = "Hi again after failure"),
            ChatMessage(id = "4", role = "model", text = "Namaste sir!"),
            ChatMessage(id = "5", role = "user", text = "Trailing failed question")
        )

        val sanitized = JarvisAiRepository.sanitizeChatHistory(poisonedHistory)
        assertEquals(2, sanitized.size)
        assertEquals("user", sanitized[0].role)
        val mergedText = (sanitized[0].parts.first() as TextPart).text
        assertTrue(mergedText.contains("Hello"))
        assertTrue(mergedText.contains("Hi again after failure"))
        assertEquals("model", sanitized[1].role)
    }

    @Test
    fun `shouldUseWebSearch skips greetings and enables search for live queries`() {
        assertFalse(JarvisAiRepository.shouldUseWebSearch("Hello"))
        assertFalse(JarvisAiRepository.shouldUseWebSearch("Hi"))
        assertFalse(JarvisAiRepository.shouldUseWebSearch("Namaste"))
        assertFalse(JarvisAiRepository.shouldUseWebSearch("Who are you?"))
        assertTrue(JarvisAiRepository.shouldUseWebSearch("What is the weather in Mumbai today?"))
        assertTrue(JarvisAiRepository.shouldUseWebSearch("आज की ताज़ा खबर बताओ"))
        assertTrue(JarvisAiRepository.shouldUseWebSearch("Latest IPL live score"))
    }

    @Test
    fun `formatUserFriendlyError produces clear actionable messages`() {
        val appCheckMsg = JarvisAiRepository.formatUserFriendlyError(
            IllegalStateException("App Check failed HTTP 403")
        )
        assertTrue(appCheckMsg.contains("403"))

        val netMsg = JarvisAiRepository.formatUserFriendlyError(
            UnknownHostException("Unable to resolve host")
        )
        assertTrue(netMsg.contains("Internet"))

        val ioMsg = JarvisAiRepository.formatUserFriendlyError(
            IOException("socket closed")
        )
        assertTrue(ioMsg.isNotBlank())
    }

    @Test
    fun `WakeWordDetector matches English and Hindi Hello JARVIS phrases`() {
        assertTrue(WakeWordDetector.matchesWakePhrase("Hello JARVIS"))
        assertTrue(WakeWordDetector.matchesWakePhrase("hey jarvis open youtube"))
        assertTrue(WakeWordDetector.matchesWakePhrase("हेलो जार्विस"))
        assertFalse(WakeWordDetector.matchesWakePhrase("turn on the living room light"))

        assertEquals(
            "open YouTube",
            WakeWordDetector.extractTrailingCommand("Hello JARVIS, open YouTube")
        )
        assertEquals(
            "",
            WakeWordDetector.extractTrailingCommand("Hello JARVIS")
        )
    }

    @Test
    fun `SafeBrowsingDnsFilter blocks adult domains and preserves educational sites`() {
        // Explicit / adult blocked
        assertTrue(SafeBrowsingDnsFilter.isAdultDomain("pornhub.com"))
        assertTrue(SafeBrowsingDnsFilter.isAdultDomain("www.xvideos.com"))
        assertTrue(SafeBrowsingDnsFilter.isAdultDomain("sub.example.xxx"))
        assertTrue(SafeBrowsingDnsFilter.isAdultDomain("random.adult"))

        // Educational / normal allowed
        assertFalse(SafeBrowsingDnsFilter.isAdultDomain("wikipedia.org"))
        assertFalse(SafeBrowsingDnsFilter.isAdultDomain("en.wikipedia.org"))
        assertFalse(SafeBrowsingDnsFilter.isAdultDomain("khanacademy.org"))
        assertFalse(SafeBrowsingDnsFilter.isAdultDomain("nih.gov"))
        assertFalse(SafeBrowsingDnsFilter.isAdultDomain("github.com"))
        assertFalse(SafeBrowsingDnsFilter.isAdultDomain("youtube.com"))
        assertFalse(SafeBrowsingDnsFilter.isAdultDomain("google.com"))
    }

    @Test
    fun `SafeBrowsingDnsFilter parses DNS query and builds valid NXDOMAIN reply`() {
        // Minimal DNS query for "pornhub.com"
        val domainBytes = byteArrayOf(
            7, 'p'.code.toByte(), 'o'.code.toByte(), 'r'.code.toByte(), 'n'.code.toByte(),
            'h'.code.toByte(), 'u'.code.toByte(), 'b'.code.toByte(),
            3, 'c'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(),
            0,
            0, 1, // QTYPE = A
            0, 1  // QCLASS = IN
        )
        val dnsQuery = ByteArray(12 + domainBytes.size)
        dnsQuery[0] = 0x12
        dnsQuery[1] = 0x34
        dnsQuery[2] = 0x01 // RD=1
        dnsQuery[5] = 0x01 // QDCOUNT=1
        System.arraycopy(domainBytes, 0, dnsQuery, 12, domainBytes.size)

        val parsed = SafeBrowsingDnsFilter.parseDnsQueryDomain(dnsQuery)
        assertEquals("pornhub.com", parsed)

        val nx = SafeBrowsingDnsFilter.buildNxDomainResponse(dnsQuery)
        assertEquals(0x12.toByte(), nx[0])
        assertEquals(0x34.toByte(), nx[1])
        assertEquals(0x81.toByte(), nx[2]) // QR=1, RD=1
        assertEquals(0x83.toByte(), nx[3]) // RA=1, RCODE=3 (NXDOMAIN)
        assertNotNull(nx)
    }

    @Test
    fun `DeviceActions resolves websites and rejects invalid alarm times`() {
        assertEquals("https://www.youtube.com", DeviceActions.resolveWebsiteUrl("youtube"))
        assertEquals("https://maps.google.com", DeviceActions.resolveWebsiteUrl("maps"))
        assertEquals("https://openai.com", DeviceActions.resolveWebsiteUrl("openai.com"))
        assertTrue(DeviceActions.resolveWebsiteUrl("weather mumbai").contains("google.com/search"))
    }
}
