package org.mensaplan.app

import java.security.PublicKey
import java.security.cert.Certificate
import java.security.interfaces.DSAPublicKey
import java.security.interfaces.ECPublicKey
import java.security.interfaces.RSAPublicKey
import javax.net.ssl.SSLPeerUnverifiedException
import okhttp3.Interceptor
import okhttp3.Response

// OkHttp has verified the host and built the trusted chain. Check it before
// sending HTTP headers or credentials, including on pooled connections.
internal object PortalTls : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        checkCertificates(chain.connection()?.handshake()?.peerCertificates.orEmpty())
        return chain.proceed(chain.request())
    }

    internal fun checkCertificates(certificates: List<Certificate>) {
        if (certificates.isEmpty() || certificates.any { !accepted(it.publicKey) }) {
            throw SSLPeerUnverifiedException("Unzulässiger Zertifikatsschlüssel")
        }
    }

    private fun accepted(key: PublicKey): Boolean = when (key) {
        is RSAPublicKey -> key.modulus.bitLength() >= 2048
        is ECPublicKey -> key.params?.let { it.curve.field.fieldSize >= 224 } == true
        is DSAPublicKey -> key.params?.let { it.p.bitLength() >= 2048 && it.q.bitLength() >= 224 } == true
        else -> false
    }
}
