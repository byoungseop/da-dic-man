package dadic.auth.service;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.io.UncheckedIOException;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.LinkedList;
import java.util.Optional;

import javax.imageio.ImageIO;

import org.springframework.stereotype.Service;

import jakarta.servlet.http.HttpSession;

/**
 * 텍스트 캡차를 직접 만든다(R-M-37, 02 공통 구조 3.4).
 * 정답은 세션에 두며 한 번 확인하면 지운다.
 */
@Service
public class CaptchaService {

    public static final String ATTR = "dadic.captcha";
    private static final String RATE_ATTR = "dadic.captcha.issued";

    /** 헷갈리는 글자(0, O, 1, I, L)를 뺀 영문 대문자와 숫자 */
    static final String CHARS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    static final int LENGTH = 5;
    private static final int WIDTH = 160;
    private static final int HEIGHT = 50;
    private static final long TTL_MILLIS = 3 * 60 * 1000L;
    private static final int REFRESH_LIMIT = 10;
    private static final long WINDOW_MILLIS = 60 * 1000L;

    public static class State implements Serializable {
        public final String answer;
        public final long createdAt;

        State(String answer, long createdAt) {
            this.answer = answer;
            this.createdAt = createdAt;
        }
    }

    private static class RateWindow implements Serializable {
        final LinkedList<Long> issuedAt = new LinkedList<>();
    }

    private final SecureRandom random = new SecureRandom();
    private final Clock clock;

    public CaptchaService(Clock clock) {
        this.clock = clock;
    }

    /** 새 캡차 이미지(PNG). 분당 횟수를 넘으면 비어 있다 */
    public Optional<byte[]> issue(HttpSession session) {
        long now = clock.millis();
        RateWindow window = (RateWindow) session.getAttribute(RATE_ATTR);
        if (window == null) {
            window = new RateWindow();
        }
        while (!window.issuedAt.isEmpty() && now - window.issuedAt.getFirst() >= WINDOW_MILLIS) {
            window.issuedAt.removeFirst();
        }
        if (window.issuedAt.size() >= REFRESH_LIMIT) {
            session.setAttribute(RATE_ATTR, window);
            return Optional.empty();
        }
        window.issuedAt.addLast(now);
        session.setAttribute(RATE_ATTR, window);

        StringBuilder text = new StringBuilder();
        for (int i = 0; i < LENGTH; i++) {
            text.append(CHARS.charAt(random.nextInt(CHARS.length())));
        }
        session.setAttribute(ATTR, new State(text.toString().toLowerCase(), now));
        return Optional.of(draw(text.toString()));
    }

    /** 맞든 틀리든 한 번 확인하면 정답을 지운다. 대소문자는 구분하지 않고 3분이 지나면 틀린 것이다 */
    public boolean verify(HttpSession session, String input) {
        Object stored = session.getAttribute(ATTR);
        session.removeAttribute(ATTR);
        if (!(stored instanceof State state) || input == null) {
            return false;
        }
        if (clock.millis() - state.createdAt > TTL_MILLIS) {
            return false;
        }
        return state.answer.equals(input.trim().toLowerCase());
    }

    private byte[] draw(String text) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(245, 247, 247));
            g.fillRect(0, 0, WIDTH, HEIGHT);

            g.setStroke(new BasicStroke(1.3f));
            for (int i = 0; i < 5; i++) {
                g.setColor(randomColor(110, 200));
                g.drawLine(random.nextInt(WIDTH), random.nextInt(HEIGHT), random.nextInt(WIDTH), random.nextInt(HEIGHT));
            }
            for (int i = 0; i < 90; i++) {
                image.setRGB(random.nextInt(WIDTH), random.nextInt(HEIGHT), randomColor(100, 210).getRGB());
            }

            int cell = WIDTH / (text.length() + 1);
            for (int i = 0; i < text.length(); i++) {
                float size = 28f + random.nextInt(8);
                g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 30).deriveFont(size));
                g.setColor(randomColor(20, 110));
                int x = cell / 2 + cell * i + random.nextInt(6);
                int y = 34 + random.nextInt(8);
                double angle = (random.nextDouble() - 0.5) * 0.6;
                AffineTransform original = g.getTransform();
                g.rotate(angle, x, y);
                g.drawString(String.valueOf(text.charAt(i)), x, y);
                g.setTransform(original);
            }

            g.setStroke(new BasicStroke(1.6f));
            g.setColor(randomColor(60, 150));
            int y1 = 12 + random.nextInt(26);
            int y2 = 12 + random.nextInt(26);
            g.drawLine(0, y1, WIDTH, y2);
        } finally {
            g.dispose();
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Color randomColor(int min, int max) {
        int range = max - min;
        return new Color(min + random.nextInt(range), min + random.nextInt(range), min + random.nextInt(range));
    }
}
