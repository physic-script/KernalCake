package com.kernelcake.root

import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.File
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.interfaces.RSAPrivateCrtKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.RSAPublicKeySpec
import java.util.Date

data class QuestAdbIdentity(val privateKey:PrivateKey,val certificate:Certificate)

/** App-private ADB identity used only for the headset's own Wireless debugging service. */
class QuestAdbKeyStore(private val directory:File) {
    private val keyFile=File(directory,"adbkey.pk8")
    private val certFile=File(directory,"adbkey.crt")

    @Synchronized fun loadOrCreate():QuestAdbIdentity {
        directory.mkdirs()
        val key=runCatching { if(keyFile.exists()) KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(keyFile.readBytes())) else null }.getOrNull()
        val cert=runCatching { if(certFile.exists()) certFile.inputStream().use { CertificateFactory.getInstance("X.509").generateCertificate(it) } else null }.getOrNull()
        if(key!=null && cert!=null && publicFromPrivate(key)?.encoded?.contentEquals(cert.publicKey.encoded)==true) return QuestAdbIdentity(key,cert)
        val pair=KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val subject=X500Name("CN=KernelCake, O=KernelCake")
        val now=System.currentTimeMillis()
        val builder=JcaX509v3CertificateBuilder(subject,BigInteger.valueOf(now),Date(now-86_400_000L),Date(now+5L*365L*86_400_000L),subject,pair.public)
        val certificate=JcaX509CertificateConverter().getCertificate(builder.build(JcaContentSignerBuilder("SHA256withRSA").build(pair.private)))
        keyFile.writeBytes(pair.private.encoded); certFile.writeBytes(certificate.encoded)
        return QuestAdbIdentity(pair.private,certificate)
    }

    private fun publicFromPrivate(key:PrivateKey):PublicKey? {
        val rsa=key as? RSAPrivateCrtKey ?: return null
        return runCatching { KeyFactory.getInstance("RSA").generatePublic(RSAPublicKeySpec(rsa.modulus,rsa.publicExponent)) }.getOrNull()
    }
}
