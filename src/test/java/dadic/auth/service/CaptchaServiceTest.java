package dadic.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

class CaptchaServiceTest {

    static class MutableClock extends Clock {
        long millis = 1_000_000L;

        @Override
        public ZoneId getZone() {
            return ZoneId.of("Asia/Seoul");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(millis);
        }
    }

    @BeforeAll
    static void headless() {
        System.setProperty("java.awt.headless", "true");
    }

    private String answer(MockHttpSession session) {
        return ((CaptchaService.State) session.getAttribute(CaptchaService.ATTR)).answer;
    }

    @Test
    void issuesPngAndAcceptsCorrectAnswerIgnoringCase() {
        MutableClock clock = new MutableClock();
        CaptchaService service = new CaptchaService(clock);
        MockHttpSession session = new MockHttpSession();

        Optional<byte[]> image = service.issue(session);

        assertTrue(image.isPresent());
        byte[] png = image.get();
        assertEquals((byte) 0x89, png[0]);
        assertEquals('P', png[1]);
        String answer = answer(session);
        assertEquals(CaptchaService.LENGTH, answer.length());
        assertTrue(service.verify(session, answer.toUpperCase()));
    }

    @Test
    void answerIsUsedOnlyOnce() {
        CaptchaService service = new CaptchaService(new MutableClock());
        MockHttpSession session = new MockHttpSession();
        service.issue(session);
        String answer = answer(session);

        assertFalse(service.verify(session, "WRONG"));
        assertNull(session.getAttribute(CaptchaService.ATTR));
        assertFalse(service.verify(session, answer));
    }

    @Test
    void answerExpiresAfterThreeMinutes() {
        MutableClock clock = new MutableClock();
        CaptchaService service = new CaptchaService(clock);
        MockHttpSession session = new MockHttpSession();
        service.issue(session);
        String answer = answer(session);

        clock.millis += 3 * 60 * 1000L + 1;

        assertFalse(service.verify(session, answer));
    }

    @Test
    void refreshIsLimitedToTenPerMinute() {
        MutableClock clock = new MutableClock();
        CaptchaService service = new CaptchaService(clock);
        MockHttpSession session = new MockHttpSession();

        for (int i = 0; i < 10; i++) {
            assertTrue(service.issue(session).isPresent());
        }
        assertTrue(service.issue(session).isEmpty());

        clock.millis += 61_000L;
        assertTrue(service.issue(session).isPresent());
    }

    @Test
    void charactersExcludeConfusingOnes() {
        for (char c : new char[] { '0', 'O', '1', 'I', 'L' }) {
            assertFalse(CaptchaService.CHARS.indexOf(c) >= 0, "excluded: " + c);
        }
        assertNotNull(CaptchaService.CHARS);
    }

    @Test
    void verifyWithoutIssueFails() {
        CaptchaService service = new CaptchaService(new MutableClock());
        assertFalse(service.verify(new MockHttpSession(), "ABCDE"));
    }
}
