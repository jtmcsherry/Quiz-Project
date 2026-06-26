package database;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PasswordHasherTest {

    @Test
    void testHashAndVerify() {
        String password = "mySecretPassword!";
        String hash = PasswordHasher.hash(password);
        assertNotNull(hash);
        assertTrue(hash.contains(":"));
        assertTrue(PasswordHasher.verify(password, hash));
    }

    @Test
    void testWrongPasswordFails() {
        String hash = PasswordHasher.hash("correctpassword");
        assertFalse(PasswordHasher.verify("wrongpassword", hash));
    }

    @Test
    void testDifferentSalts() {
        String hash1 = PasswordHasher.hash("samepassword");
        String hash2 = PasswordHasher.hash("samepassword");
        assertNotEquals(hash1, hash2);
        assertTrue(PasswordHasher.verify("samepassword", hash1));
        assertTrue(PasswordHasher.verify("samepassword", hash2));
    }

    @Test
    void testEmptyPassword() {
        String hash = PasswordHasher.hash("");
        assertTrue(PasswordHasher.verify("", hash));
    }

    @Test
    void testMalformedHash() {
        assertFalse(PasswordHasher.verify("password", "invalidhash"));
        assertFalse(PasswordHasher.verify("password", "onlyonecolontest"));
    }
}
