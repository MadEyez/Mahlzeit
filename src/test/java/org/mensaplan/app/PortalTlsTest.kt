package org.mensaplan.app

import java.net.InetAddress
import java.security.KeyPairGenerator
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Assert.*
import org.junit.Test

class PortalTlsTest {
    private val root = HeldCertificate.Builder().certificateAuthority(1).build()

    private fun rsa(bits: Int) = HeldCertificate.Builder().keyPair(
        KeyPairGenerator.getInstance("RSA").apply { initialize(bits) }.generateKeyPair()
    )

    private fun server(
        leaf: HeldCertificate,
        issuer: HeldCertificate? = null,
        trusted: HeldCertificate = root,
        test: (MockWebServer, Portal) -> Unit
    ) {
        val intermediates = listOfNotNull(issuer?.certificate).toTypedArray()
        val identity = HandshakeCertificates.Builder().heldCertificate(leaf, *intermediates).build()
        val trust = HandshakeCertificates.Builder().addTrustedCertificate(trusted.certificate).build()
        val loopback = InetAddress.getByAddress("localhost", byteArrayOf(127, 0, 0, 1))
        val client = OkHttpClient.Builder()
            .dns { listOf(loopback) }
            .sslSocketFactory(trust.sslSocketFactory(), trust.trustManager)
        MockWebServer().use { mock ->
            mock.useHttps(identity.sslSocketFactory(), false)
            mock.start(loopback, 0)
            mock.enqueue(MockResponse().setBody("""{"token":"test"}"""))
            test(mock, Portal(mock.url("/").toString(), client))
        }
    }

    @Test fun acceptsRsa2048AndEcIssuer() {
        val leaf = rsa(2048).addSubjectAlternativeName("localhost").signedBy(root).build()
        server(leaf) { mock, portal ->
            portal.login("example", "synthetic")
            assertEquals("/auth", mock.takeRequest(1, TimeUnit.SECONDS)?.path)
        }
    }

    @Test fun rejectsShortServerKeyBeforeSendingCredentials() {
        val leaf = rsa(1024).addSubjectAlternativeName("localhost").signedBy(root).build()
        server(leaf) { mock, portal ->
            assertThrows(SSLPeerUnverifiedException::class.java) { portal.login("example", "synthetic") }
            assertEquals(0, mock.requestCount)
        }
    }

    @Test fun rejectsShortIntermediateKeyEvenWithValidLeaf() {
        val issuer = rsa(1024).certificateAuthority(0).signedBy(root).build()
        val leaf = HeldCertificate.Builder().addSubjectAlternativeName("localhost").signedBy(issuer).build()
        server(leaf, issuer) { mock, portal ->
            assertThrows(SSLPeerUnverifiedException::class.java) { portal.login("example", "synthetic") }
            assertEquals(0, mock.requestCount)
        }
    }

    @Test fun stillChecksHostname() {
        val leaf = HeldCertificate.Builder().addSubjectAlternativeName("other.invalid").signedBy(root).build()
        server(leaf) { mock, portal ->
            assertThrows(SSLPeerUnverifiedException::class.java) { portal.login("example", "synthetic") }
            assertEquals(0, mock.requestCount)
        }
    }

    @Test fun checksTrustAnchorEvenWhenOmittedByServer() {
        val anchor = rsa(1024).certificateAuthority(0).build()
        val leaf = HeldCertificate.Builder().addSubjectAlternativeName("localhost").signedBy(anchor).build()
        server(leaf, trusted = anchor) { mock, portal ->
            assertThrows(SSLPeerUnverifiedException::class.java) { portal.login("example", "synthetic") }
            assertEquals(0, mock.requestCount)
        }
    }

    @Test fun rejectsRemoteCleartextBeforeConnecting() {
        assertThrows(IllegalArgumentException::class.java) { Portal("http://example.invalid/") }
    }

    @Test fun stillRejectsUntrustedIssuer() {
        val other = HeldCertificate.Builder().certificateAuthority(0).build()
        val leaf = HeldCertificate.Builder().addSubjectAlternativeName("localhost").signedBy(other).build()
        server(leaf, other) { mock, portal ->
            assertThrows(SSLHandshakeException::class.java) { portal.login("example", "synthetic") }
            assertEquals(0, mock.requestCount)
        }
    }

    @Test fun rejectsMissingCertificateChain() {
        assertThrows(SSLPeerUnverifiedException::class.java) { PortalTls.checkCertificates(emptyList()) }
    }
}
