package com.example.jarvis.vpn

import java.nio.ByteBuffer

/**
 * Pure Kotlin DNS domain filter and packet helper for SafeBrowsingVpnService.
 * Never records or persists browsing history.
 */
object SafeBrowsingDnsFilter {

    // Educational, medical, professional, and normal sites explicitly protected from false positives.
    private val ALLOWLIST_DOMAINS = setOf(
        "wikipedia.org",
        "khanacademy.org",
        "coursera.org",
        "edx.org",
        "nih.gov",
        "who.int",
        "mayoclinic.org",
        "webmd.com",
        "healthline.com",
        "github.com",
        "stackoverflow.com",
        "developer.android.com",
        "google.com",
        "youtube.com",
        "instagram.com",
        "linkedin.com",
        "bbc.com",
        "reuters.com",
        "medium.com"
    )

    // Curated explicit/adult domain suffixes (non-exhaustive; paired upstream with 1.1.1.3 Family DNS).
    private val BLOCKED_DOMAIN_SUFFIXES = setOf(
        "pornhub.com",
        "xvideos.com",
        "xnxx.com",
        "xhamster.com",
        "redtube.com",
        "youporn.com",
        "tube8.com",
        "spankbang.com",
        "brazzers.com",
        "onlyfans.com",
        "chaturbate.com",
        "stripchat.com",
        "bongacams.com",
        "cam4.com",
        "livejasmin.com",
        "eporner.com",
        "hentaihaven.xxx",
        "nhentai.net",
        "rule34.xxx",
        "erome.com",
        "fapello.com",
        "sex.com",
        "porn.com",
        "xxx.com"
    )

    private val BLOCKED_TLDS = setOf("xxx", "porn", "sex", "adult")

    private val BLOCKED_TOKENS = listOf(
        "porn", "xxx", "xvideo", "xnxx", "xhamster", "hentai", "nsfw", "camgirl", "escort", "erotica"
    )

    fun isAdultDomain(rawDomain: String): Boolean {
        val domain = rawDomain.trim().trimEnd('.').lowercase()
        if (domain.isBlank()) return false

        // Always allow educational, professional, and major general sites
        if (ALLOWLIST_DOMAINS.any { domain == it || domain.endsWith(".$it") }) {
            return false
        }

        val tld = domain.substringAfterLast('.', "")
        if (tld in BLOCKED_TLDS) return true

        if (BLOCKED_DOMAIN_SUFFIXES.any { domain == it || domain.endsWith(".$it") }) {
            return true
        }

        // Token check across domain labels (avoids matching inside benign allowlisted roots)
        val labels = domain.split('.')
        return labels.any { label ->
            BLOCKED_TOKENS.any { token -> label.contains(token) }
        }
    }

    /**
     * Extracts the first queried domain name from a raw DNS message buffer.
     */
    fun parseDnsQueryDomain(dnsPayload: ByteArray, length: Int = dnsPayload.size): String? {
        if (length < 13) return null
        val qdCount = ((dnsPayload[4].toInt() and 0xFF) shl 8) or (dnsPayload[5].toInt() and 0xFF)
        if (qdCount == 0) return null

        val sb = StringBuilder()
        var pos = 12
        var guard = 0
        while (pos < length && guard++ < 64) {
            val labelLen = dnsPayload[pos].toInt() and 0xFF
            if (labelLen == 0) break
            // Reject compression pointers in question section
            if ((labelLen and 0xC0) != 0) return null
            pos++
            if (pos + labelLen > length) return null
            if (sb.isNotEmpty()) sb.append('.')
            for (i in 0 until labelLen) {
                val ch = dnsPayload[pos + i].toInt() and 0xFF
                sb.append(ch.toChar())
            }
            pos += labelLen
        }
        return sb.toString().takeIf { it.isNotBlank() }
    }

    /**
     * Builds a valid DNS NXDOMAIN response payload matching the incoming query ID and question.
     */
    fun buildNxDomainResponse(dnsQuery: ByteArray, length: Int = dnsQuery.size): ByteArray {
        val resp = dnsQuery.copyOf(length)
        if (resp.size < 12) return resp
        // Flags: QR=1 (response), RD copied, RA=1, RCODE=3 (NXDOMAIN)
        resp[2] = (0x81 or (resp[2].toInt() and 0x01)).toByte()
        resp[3] = 0x83.toByte()
        // Zero ANCOUNT, NSCOUNT, ARCOUNT
        resp[6] = 0; resp[7] = 0
        resp[8] = 0; resp[9] = 0
        resp[10] = 0; resp[11] = 0
        return resp
    }

    /**
     * Wraps a UDP DNS response payload back into an IPv4 + UDP packet swapping src/dst.
     */
    fun wrapUdpIpv4Response(
        origPacket: ByteArray,
        ipHeaderLen: Int,
        dnsResponse: ByteArray
    ): ByteArray {
        val udpLen = 8 + dnsResponse.size
        val totalLen = ipHeaderLen + udpLen
        val out = ByteArray(totalLen)

        // Copy original IP header and swap source/destination IPv4 addresses
        System.arraycopy(origPacket, 0, out, 0, ipHeaderLen)
        out[2] = ((totalLen ushr 8) and 0xFF).toByte()
        out[3] = (totalLen and 0xFF).toByte()
        out[8] = 64.toByte() // TTL
        out[9] = 17.toByte() // UDP
        // Swap src (12..15) <-> dst (16..19)
        for (i in 0 until 4) {
            out[12 + i] = origPacket[16 + i]
            out[16 + i] = origPacket[12 + i]
        }
        // Recompute IPv4 header checksum
        out[10] = 0
        out[11] = 0
        val ipChecksum = computeIpv4Checksum(out, ipHeaderLen)
        out[10] = ((ipChecksum ushr 8) and 0xFF).toByte()
        out[11] = (ipChecksum and 0xFF).toByte()

        // UDP header: swap src port <-> dst port
        out[ipHeaderLen] = origPacket[ipHeaderLen + 2]
        out[ipHeaderLen + 1] = origPacket[ipHeaderLen + 3]
        out[ipHeaderLen + 2] = origPacket[ipHeaderLen]
        out[ipHeaderLen + 3] = origPacket[ipHeaderLen + 1]
        out[ipHeaderLen + 4] = ((udpLen ushr 8) and 0xFF).toByte()
        out[ipHeaderLen + 5] = (udpLen and 0xFF).toByte()
        out[ipHeaderLen + 6] = 0 // UDP checksum optional in IPv4
        out[ipHeaderLen + 7] = 0

        System.arraycopy(dnsResponse, 0, out, ipHeaderLen + 8, dnsResponse.size)
        return out
    }

    private fun computeIpv4Checksum(header: ByteArray, headerLen: Int): Int {
        var sum = 0
        var i = 0
        while (i < headerLen - 1) {
            val word = ((header[i].toInt() and 0xFF) shl 8) or (header[i + 1].toInt() and 0xFF)
            sum += word
            i += 2
        }
        while ((sum ushr 16) != 0) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return sum.inv() and 0xFFFF
    }

    fun extractIpv4UdpDstPort(packet: ByteArray, length: Int): Triple<Int, Int, Int>? {
        if (length < 28) return null
        val version = (packet[0].toInt() ushr 4) and 0x0F
        if (version != 4) return null
        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (ihl < 20 || length < ihl + 8) return null
        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 17) return null // UDP only
        val dstPort = ((packet[ihl + 2].toInt() and 0xFF) shl 8) or (packet[ihl + 3].toInt() and 0xFF)
        val udpPayloadLen = (((packet[ihl + 4].toInt() and 0xFF) shl 8) or (packet[ihl + 5].toInt() and 0xFF)) - 8
        if (udpPayloadLen <= 0 || ihl + 8 + udpPayloadLen > length) return null
        return Triple(ihl, dstPort, udpPayloadLen)
    }

    fun toByteBuffer(bytes: ByteArray): ByteBuffer = ByteBuffer.wrap(bytes)
}
