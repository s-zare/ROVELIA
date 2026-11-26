package com.smarttask.unit;

import com.smarttask.domain.model.TaskPriority;
import com.smarttask.domain.model.TaskStatus;
import com.smarttask.domain.model.ValidationResult;
import com.smarttask.domain.usecase.TaskValidator;
import com.smarttask.security.InputSanitizer;
import com.smarttask.security.KeystoreCryptoManager;

import org.junit.Test;

import java.security.GeneralSecurityException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Pure JVM unit tests for TaskValidator, InputSanitizer, and AES-256-GCM PBKDF2 cryptography.
 */
public class TaskValidationAndSecurityUnitTest {

    @Test
    public void validateTaskInput_rejectsEmptyOrWhitespaceTitle() {
        ValidationResult r1 = TaskValidator.validateTaskInput("", "desc", 1, 0, null, false, 15);
        assertFalse(r1.isValid());
        assertEquals(ValidationResult.ErrorType.EMPTY_TITLE, r1.getErrorType());

        ValidationResult r2 = TaskValidator.validateTaskInput("   \n\t  ", "desc", 1, 0, null, false, 15);
        assertFalse(r2.isValid());
        assertEquals(ValidationResult.ErrorType.EMPTY_TITLE, r2.getErrorType());
    }

    @Test
    public void validateTaskInput_enforcesLengthAndReminderRules() {
        StringBuilder longTitle = new StringBuilder();
        for (int i = 0; i < 160; i++) longTitle.append('a');
        ValidationResult rLong = TaskValidator.validateTaskInput(longTitle.toString(), "", 1, 0, null, false, 15);
        assertFalse(rLong.isValid());
        assertEquals(ValidationResult.ErrorType.TITLE_TOO_LONG, rLong.getErrorType());

        // Reminder enabled without deadline must fail
        ValidationResult rNoDeadline = TaskValidator.validateTaskInput("Study", "", 2, 0, null, true, 15);
        assertFalse(rNoDeadline.isValid());
        assertEquals(ValidationResult.ErrorType.REMINDER_WITHOUT_DEADLINE, rNoDeadline.getErrorType());

        // Valid task with deadline and reminder succeeds
        ValidationResult rValid = TaskValidator.validateTaskInput(
                "Prepare presentation",
                "Slides and demo",
                TaskPriority.URGENT.getLevel(),
                TaskStatus.PENDING.getCode(),
                1794580000000L,
                true,
                60
        );
        assertTrue(rValid.isValid());
    }

    @Test
    public void inputSanitizer_stripsControlCharsAndNormalizesTags() {
        String dirty = "   Finish\u0000\u0007 Report \r\n ";
        assertEquals("Finish Report", InputSanitizer.sanitizeSingleLineBounded(dirty, 100));
        assertEquals("دانشگاه", InputSanitizer.sanitizeTagName(" #دانشگاه "));
        assertTrue(InputSanitizer.isValidHexColor("#0F6D6A"));
        assertFalse(InputSanitizer.isValidHexColor("javascript:alert(1)"));
    }

    @Test
    public void shortLegacyPassphrase_canRestoreButCannotCreateNewBackups() throws Exception {
        KeystoreCryptoManager crypto = new KeystoreCryptoManager();
        String legacy = "{\"envelopeVersion\":1,\"cipherType\":\"AES_256_GCM_PBKDF2_V1\",\"iterations\":100000,\"salt\":\"X5+ojqzz8JurtMhpt3tV0w==\",\"iv\":\"ziiSUQ5srB8qNZE1\",\"ciphertext\":\"ZhfM1Z8yG4aWwIf4kmNM5no+NtWZExIPz3aQ8g==\"}";
        assertEquals("یادآور", crypto.decryptWithPassphrase(legacy, "1234".toCharArray()));
        try {
            crypto.encryptWithPassphrase("new", "1234".toCharArray());
            fail("Expected the new export policy to reject a short passphrase");
        } catch (GeneralSecurityException expected) {
            // Import compatibility and new export policy have different bounds.
        }
    }

    @Test
    public void aesGcmPassphraseEncryption_roundTripsAndRejectsTampering() throws Exception {
        KeystoreCryptoManager crypto = new KeystoreCryptoManager();
        String secretPayload = "{\"backupFormatVersion\":1,\"tasks\":[{\"title\":\"پروژه مهندسی نرم‌افزار\"}]}";
        char[] pass = "StrongPass!2026".toCharArray();

        String encryptedEnvelope = crypto.encryptWithPassphrase(secretPayload, pass);
        assertFalse(encryptedEnvelope.contains("پروژه"));

        String decrypted = crypto.decryptWithPassphrase(encryptedEnvelope, pass);
        assertEquals(secretPayload, decrypted);

        // Wrong passphrase must fail authentication
        try {
            crypto.decryptWithPassphrase(encryptedEnvelope, "WrongPass".toCharArray());
            fail("Expected GeneralSecurityException for wrong passphrase");
        } catch (GeneralSecurityException expected) {
            // Expected AEADBadTagException / GeneralSecurityException
        }
    }
}
