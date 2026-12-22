package com.ravi.kavach

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsTest {

    private fun dnsQuery(name: String, type: Int = 1, edns: Boolean = true): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        out.write(byteArrayOf(0x12, 0x34, 0x01, 0x00, 0, 1, 0, 0, 0, 0, 0, if (edns) 1 else 0))
        for (l in name.split('.')) { out.write(l.length); out.write(l.toByteArray()) }
        out.write(0); out.write(0); out.write(type); out.write(0); out.write(1)
        if (edns) out.write(byteArrayOf(0, 0, 41, 0x10, 0, 0, 0, 0, 0, 0, 0))
        return out.toByteArray()
    }

    private fun ipUdp(dns: ByteArray, dstPort: Int = 53): ByteArray {
        val p = ByteArray(28 + dns.size)
        p[0] = 0x45; p[2] = (p.size ushr 8).toByte(); p[3] = p.size.toByte(); p[8] = 64; p[9] = 17
        byteArrayOf(10, 111, 222.toByte(), 1).copyInto(p, 12)
        byteArrayOf(10, 111, 222.toByte(), 2).copyInto(p, 16)
        p[20] = 0x9C.toByte(); p[21] = 0x40                       // src port 40000
        p[22] = (dstPort ushr 8).toByte(); p[23] = dstPort.toByte()
        p[24] = ((8 + dns.size) ushr 8).toByte(); p[25] = (8 + dns.size).toByte()
        dns.copyInto(p, 28)
        return p
    }

    private fun u16(b: ByteArray, o: Int) = ((b[o].toInt() and 0xFF) shl 8) or (b[o + 1].toInt() and 0xFF)

    @Test fun parsesQuery() {
        val pkt = ipUdp(dnsQuery("WWW.Instagram.com"))
        val q = DnsPacket.parse(pkt, pkt.size)
        assertNotNull(q)
        assertEquals("www.instagram.com", q!!.name)
        assertEquals(40000, q.srcPort)
    }

    @Test fun ignoresNonDns() {
        val pkt = ipUdp(dnsQuery("google.com"), dstPort = 443)
        assertNull(DnsPacket.parse(pkt, pkt.size))
        assertNull(DnsPacket.parse(ByteArray(10), 10))
        val v6 = ipUdp(dnsQuery("google.com")).also { it[0] = 0x60 }
        assertNull(DnsPacket.parse(v6, v6.size))
    }

    @Test fun nxdomainReplyIsValid() {
        val pkt = ipUdp(dnsQuery("instagram.com"))
        val q = DnsPacket.parse(pkt, pkt.size)!!
        val r = DnsPacket.nxdomain(q.dns)
        assertEquals(0x1234, u16(r, 0))
        assertEquals(0x81, r[2].toInt() and 0xFF)   // QR + RD
        assertEquals(0x83, r[3].toInt() and 0xFF)   // RA + NXDOMAIN
        assertEquals(1, u16(r, 4)); assertEquals(0, u16(r, 10))
        assertEquals("instagram.com", DnsPacket.readName(r))
        assertEquals(12 + 15 + 4, r.size)            // EDNS हटा

        val wrapped = DnsPacket.wrap(q, r)
        // IP header checksum सही
        assertEquals(0, DnsPacket.checksum(wrapped, 0, 20, 0))
        // UDP checksum सही
        var pseudo = 0L
        for (i in 12 until 20 step 2) pseudo += u16(wrapped, i)
        pseudo += 17 + (wrapped.size - 20)
        assertEquals(0, DnsPacket.checksum(wrapped, 20, wrapped.size - 20, pseudo))
        // पते उल्टे
        assertEquals(53, u16(wrapped, 20)); assertEquals(40000, u16(wrapped, 22))
        assertEquals(2, wrapped[15].toInt()); assertEquals(1, wrapped[19].toInt())
    }

    @Test fun filterBlocksFamiliesButNotEssentials() {
        val all = Category.entries.map { it.id }.toSet()
        val set = DnsFilter.domainsFor(all, listOf("https://www.example-block.in/"))
        for (n in listOf(
            "instagram.com", "www.instagram.com", "scontent.cdninstagram.com", "i.instagram.com.",
            "m.facebook.com", "mbasic.facebook.com", "web.facebook.com", "edge-chat.messenger.com",
            "web.telegram.org", "t.me", "telesco.pe", "app.snapchat.com", "cf-st.sc-cdn.net",
            "www.picuki.com", "threads.net", "example-block.in", "www.example-block.in",
        )) assertTrue(n, DnsFilter.isBlocked(n, set))
        for (n in listOf(
            "whatsapp.com", "web.whatsapp.com", "mmg.whatsapp.net", "graph.facebook.com",
            "google.com", "www.youtube.com", "youtube.com", "chatgpt.com", "notinstagram.com",
            "facebook.com.evil.xyz", "ibps.in", "sbi.co.in", "github.com", "raw.githubusercontent.com",
        )) assertFalse(n, DnsFilter.isBlocked(n, set))
    }

    @Test fun categoriesOffMeansNothingBlocked() {
        val set = DnsFilter.domainsFor(emptySet(), emptyList())
        assertFalse(DnsFilter.isBlocked("instagram.com", set))
    }
}
