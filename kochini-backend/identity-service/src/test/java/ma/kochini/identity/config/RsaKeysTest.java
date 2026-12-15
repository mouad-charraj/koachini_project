package ma.kochini.identity.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.KeyPair;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class RsaKeysTest {

    @Test
    void parsesPemAndBareBase64AndDerivesThePublicKey() {
        KeyPair generated = RsaKeys.generate();
        String b64 = Base64.getEncoder().encodeToString(generated.getPrivate().getEncoded());
        String pem = "-----BEGIN PRIVATE KEY-----\n" + b64.replaceAll("(.{64})", "$1\n") + "\n-----END PRIVATE KEY-----\n";

        assertThat(RsaKeys.parsePkcs8(pem).getPublic()).isEqualTo(generated.getPublic());
        assertThat(RsaKeys.parsePkcs8(b64).getPublic()).isEqualTo(generated.getPublic());
        // .env files often carry the PEM on one line with literal \n
        assertThat(RsaKeys.parsePkcs8(pem.replace("\n", "\\n")).getPublic()).isEqualTo(generated.getPublic());
    }

    @Test
    void rejectsGarbage() {
        assertThatThrownBy(() -> RsaKeys.parsePkcs8("not a key"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PKCS#8");
    }
}
