package io.github.some_example_name;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;

import java.util.HashSet;
import java.util.Set;

public class OddOneOutGame extends ApplicationAdapter {
    private static final float WORLD_W = 1280f;
    private static final float WORLD_H = 720f;
    private static final boolean DEBUG_HITBOX = false; // เปลี่ยนเป็น true เพื่อดูกรอบปุ่มสีแดง

    private enum State { MENU, SPINNING, PLAYING, REVEAL, SUMMARY }
    private enum Mode { TEN_ROUNDS, ENDLESS }

    private static final String[] CATEGORIES = {
        "SHAPES", "ORIENTATION", "DOT_COUNT", "RING_FRAME",
        "SPLIT_BAR", "CORNER_PIN", "SCALE_SHIFT", "CONTRAST"
    };

    private Viewport viewport;
    private ShapeRenderer shapes;
    private SpriteBatch batch;
    private BitmapFont font;
    private BitmapFont bigFont;
    private GlyphLayout layout;
    private Texture menuScreenTex;
    private final Rectangle menuImgRect = new Rectangle();

    private Music bgm;
    private Sound clickSfx;
    private Sound correctSfx;
    private Sound wrongSfx;
    private boolean soundMuted = false;

    private State state = State.MENU;
    private Mode mode = Mode.TEN_ROUNDS;

    private int round = 0;
    private final int maxRounds = 10;
    private int score = 0;
    private int correctCount = 0;
    private int level = 1;
    private int lives = 3;

    private int categoryIndex = 0;
    private float spinTimer = 0f;
    private float revealTimer = 0f;

    private final int cardCount = 6;
    private final Rectangle[] cards = new Rectangle[cardCount];
    private final boolean[] selected = new boolean[cardCount];
    private final boolean[] isOdd = new boolean[cardCount];
    private int oddTargetCount = 1;
    private int baseSymbol = 0;
    private float baseHue = 200f;
    private boolean lastCorrect = false;

    private final Rectangle btnMode10 = new Rectangle();
    private final Rectangle btnModeEndless = new Rectangle();
    private final Rectangle btnStart = new Rectangle();
    private final Rectangle btnMute = new Rectangle();
    private final Rectangle btnSubmit = new Rectangle();
    private final Rectangle btnRetry = new Rectangle();
    private final Vector2 touchWorld = new Vector2();

    @Override
    public void create() {
        viewport = new FitViewport(WORLD_W, WORLD_H);
        shapes = new ShapeRenderer();
        batch = new SpriteBatch();
        font = new BitmapFont();
        font.getData().setScale(1.35f);
        bigFont = new BitmapFont();
        bigFont.getData().setScale(2.3f);
        layout = new GlyphLayout();

        menuScreenTex = new Texture("menu_screen.png");
        for (int i = 0; i < cardCount; i++) {
            cards[i] = new Rectangle();
        }

        loadAudio();
        recalcLayout();
    }

    private void loadAudio() {
        bgm = loadMusicSafe("assetsbgm.ogg", "bgm.ogg");
        if (bgm != null) {
            bgm.setLooping(true);
            bgm.setVolume(0.38f);
            if (!soundMuted) {
                bgm.play();
            }
        }

        clickSfx = loadSoundSafe("assetsclick.wav", "click.wav");
        correctSfx = loadSoundSafe("assetscorrect.wav", "correct.wav");
        wrongSfx = loadSoundSafe("assetswrong.wav", "wrong.wav");
    }

    private Music loadMusicSafe(String primary, String fallback) {
        String file = Gdx.files.internal(primary).exists() ? primary
            : (Gdx.files.internal(fallback).exists() ? fallback : null);
        if (file == null) return null;
        try {
            return Gdx.audio.newMusic(Gdx.files.internal(file));
        } catch (Exception ignored) {
            return null;
        }
    }

    private Sound loadSoundSafe(String primary, String fallback) {
        String file = Gdx.files.internal(primary).exists() ? primary
            : (Gdx.files.internal(fallback).exists() ? fallback : null);
        if (file == null) return null;
        try {
            return Gdx.audio.newSound(Gdx.files.internal(file));
        } catch (Exception ignored) {
            return null;
        }
    }

    private void playSfx(Sound sfx, float volume) {
        if (!soundMuted && sfx != null) {
            sfx.play(volume);
        }
    }

    private void setMuted(boolean muted) {
        soundMuted = muted;
        if (bgm != null) {
            if (soundMuted) {
                bgm.pause();
            } else {
                bgm.play();
            }
        }
    }

    private void toggleMute() {
        setMuted(!soundMuted);
    }

    private void recalcLayout() {
        float w = WORLD_W;
        float h = WORLD_H;

        if (menuScreenTex != null) {
            float texRatio = (float) menuScreenTex.getWidth() / menuScreenTex.getHeight();
            float worldRatio = w / h;
            float imgW, imgH;
            if (worldRatio > texRatio) {
                imgH = h;
                imgW = h * texRatio;
            } else {
                imgW = w;
                imgH = w / texRatio;
            }
            menuImgRect.set((w - imgW) / 2f, (h - imgH) / 2f, imgW, imgH);
        } else {
            menuImgRect.set(0f, 0f, w, h);
        }

        float rx = menuImgRect.x;
        float ry = menuImgRect.y;
        float rw = menuImgRect.width;
        float rh = menuImgRect.height;

        // ครอบตรงข้อความ SOUND: ON / SOUND: OFF มุมขวาบนของจอ
        btnMute.set(WORLD_W - 220f, WORLD_H - 68f, 204f, 56f);

        // ปุ่มเลือกโหมดและปุ่มเริ่มเกม
        float modeY = ry + rh * 0.185f;
        float modeH = rh * 0.095f;
        btnMode10.set(rx + rw * 0.24f, modeY, rw * 0.25f, modeH);
        btnModeEndless.set(rx + rw * 0.51f, modeY, rw * 0.25f, modeH);
        btnStart.set(rx + rw * 0.36f, ry + rh * 0.065f, rw * 0.28f, rh * 0.105f);

        int cols = 3;
        float gap = 22f;
        float topReserved = 135f;
        float bottomReserved = 135f;
        float availH = Math.max(220f, h - topReserved - bottomReserved);
        float cardH = Math.min(165f, (availH - gap) / 2f);
        float cardW = Math.min(260f, (w - 220f - gap * (cols - 1)) / cols);
        float gridW = cols * cardW + (cols - 1) * gap;
        float startX = (w - gridW) / 2f;
        float startY = bottomReserved;

        for (int i = 0; i < cardCount; i++) {
            int row = i / cols;
            int col = i % cols;
            float y = startY + (1 - row) * (cardH + gap);
            cards[i].set(startX + col * (cardW + gap), y, cardW, cardH);
        }

        btnSubmit.set(w / 2f - 130f, 38f, 260f, 54f);
        btnRetry.set(w / 2f - 140f, h * 0.20f, 280f, 60f);
    }

    private void startNewRun() {
        round = 0;
        score = 0;
        correctCount = 0;
        level = 1;
        lives = 3;
        startSpinRound();
    }

    private void startSpinRound() {
        round++;
        state = State.SPINNING;
        spinTimer = 0.85f;
        categoryIndex = MathUtils.random(0, CATEGORIES.length - 1);

        for (int i = 0; i < cardCount; i++) {
            selected[i] = false;
            isOdd[i] = false;
        }

        float twoOddChance = Math.min(0.75f, 0.35f + (level - 1) * 0.08f);
        oddTargetCount = (MathUtils.random() < twoOddChance) ? 2 : 1;

        Set<Integer> picks = new HashSet<>();
        while (picks.size() < oddTargetCount) {
            picks.add(MathUtils.random(0, cardCount - 1));
        }
        for (int idx : picks) {
            isOdd[idx] = true;
        }

        baseSymbol = MathUtils.random(0, 3);
        baseHue = MathUtils.random(0f, 360f);
    }

    private void submitAnswer() {
        int pickedCount = 0;
        boolean allMatched = true;
        for (int i = 0; i < cardCount; i++) {
            if (selected[i]) pickedCount++;
            if (selected[i] != isOdd[i]) allMatched = false;
        }
        if (pickedCount == 0) return;

        if (allMatched) {
            lastCorrect = true;
            correctCount++;
            int gained = 100 * level + (oddTargetCount == 2 ? 50 : 0);
            score += gained;
            level = 1 + (score / 450);
            playSfx(correctSfx, 0.85f);
        } else {
            lastCorrect = false;
            lives = Math.max(0, lives - 1);
            playSfx(wrongSfx, 0.85f);
        }

        state = State.REVEAL;
        revealTimer = 1.35f;
    }

    private void advanceAfterReveal() {
        if (lives <= 0) {
            state = State.SUMMARY;
            return;
        }
        if (mode == Mode.TEN_ROUNDS && round >= maxRounds) {
            state = State.SUMMARY;
            return;
        }
        startSpinRound();
    }

    @Override
    public void render() {
        float dt = Gdx.graphics.getDeltaTime();
        handleInput();

        if (state == State.SPINNING) {
            spinTimer -= dt;
            if (MathUtils.random() < 0.35f) {
                categoryIndex = MathUtils.random(0, CATEGORIES.length - 1);
            }
            if (spinTimer <= 0f) {
                state = State.PLAYING;
            }
        } else if (state == State.REVEAL) {
            revealTimer -= dt;
            if (revealTimer <= 0f) {
                advanceAfterReveal();
            }
        }

        ScreenUtils.clear(0.96f, 0.95f, 0.99f, 1f);
        viewport.apply();

        batch.setProjectionMatrix(viewport.getCamera().combined);
        shapes.setProjectionMatrix(viewport.getCamera().combined);

        if (state == State.MENU) {
            batch.begin();
            if (menuScreenTex != null) {
                batch.draw(menuScreenTex, menuImgRect.x, menuImgRect.y, menuImgRect.width, menuImgRect.height);
            }
            font.setColor(new Color(0.22f, 0.22f, 0.35f, 1f));
            String badge = (mode == Mode.TEN_ROUNDS) ? "MODE: 10 ROUNDS" : "MODE: ENDLESS";
            font.draw(batch, badge, 24f, WORLD_H - 24f);

            String soundBadge = soundMuted ? "SOUND: OFF" : "SOUND: ON";
            layout.setText(font, soundBadge);
            font.draw(batch, soundBadge, WORLD_W - layout.width - 24f, WORLD_H - 24f);
            batch.end();

            if (soundMuted || DEBUG_HITBOX) {
                Gdx.gl.glLineWidth(3f);
                shapes.begin(ShapeRenderer.ShapeType.Line);
                if (soundMuted) {
                    shapes.setColor(Color.RED);
                    shapes.line(btnMute.x, btnMute.y, btnMute.x + btnMute.width, btnMute.y + btnMute.height);
                }
                if (DEBUG_HITBOX) {
                    shapes.setColor(Color.RED);
                    shapes.rect(btnMode10.x, btnMode10.y, btnMode10.width, btnMode10.height);
                    shapes.rect(btnModeEndless.x, btnModeEndless.y, btnModeEndless.width, btnModeEndless.height);
                    shapes.rect(btnStart.x, btnStart.y, btnStart.width, btnStart.height);
                    shapes.rect(btnMute.x, btnMute.y, btnMute.width, btnMute.height);
                }
                shapes.end();
                Gdx.gl.glLineWidth(1f);
            }
            return;
        }

        shapes.begin(ShapeRenderer.ShapeType.Filled);
        switch (state) {
            case SPINNING:
            case PLAYING:
            case REVEAL:
                drawPlayShapes();
                break;
            case SUMMARY:
                drawSummaryShapes();
                break;
            default:
                break;
        }
        shapes.end();

        batch.begin();
        switch (state) {
            case SPINNING:
            case PLAYING:
            case REVEAL:
                drawPlayText();
                break;
            case SUMMARY:
                drawSummaryText();
                break;
            default:
                break;
        }
        batch.end();
    }

    private void handleInput() {
        // คีย์ลัด M สำหรับเปิด/ปิดเสียง
        if (Gdx.input.isKeyJustPressed(Input.Keys.M)) {
            toggleMute();
        }

        if (!Gdx.input.justTouched()) return;
        touchWorld.set(Gdx.input.getX(), Gdx.input.getY());
        viewport.unproject(touchWorld);
        float mx = touchWorld.x;
        float my = touchWorld.y;

        if (state == State.MENU) {
            if (btnMute.contains(mx, my)) {
                toggleMute();
            } else if (btnMode10.contains(mx, my)) {
                mode = Mode.TEN_ROUNDS;
                playSfx(clickSfx, 0.7f);
            } else if (btnModeEndless.contains(mx, my)) {
                mode = Mode.ENDLESS;
                playSfx(clickSfx, 0.7f);
            } else if (btnStart.contains(mx, my)) {
                playSfx(clickSfx, 0.8f);
                startNewRun();
            }
        } else if (state == State.PLAYING) {
            int currentPicked = 0;
            for (boolean b : selected) if (b) currentPicked++;

            for (int i = 0; i < cardCount; i++) {
                if (cards[i].contains(mx, my)) {
                    if (selected[i]) {
                        selected[i] = false;
                    } else if (currentPicked < 2) {
                        selected[i] = true;
                    }
                    playSfx(clickSfx, 0.65f);
                    break;
                }
            }
            if (btnSubmit.contains(mx, my)) {
                playSfx(clickSfx, 0.8f);
                submitAnswer();
            }
        } else if (state == State.SUMMARY) {
            if (btnRetry.contains(mx, my)) {
                playSfx(clickSfx, 0.75f);
                state = State.MENU;
            }
        }
    }

    private void drawPlayShapes() {
        Color baseCol = new Color().fromHsv(baseHue, 0.65f, 0.85f);
        Color oddCol = new Color().fromHsv((baseHue + 140f) % 360f, 0.80f, 0.92f);

        for (int i = 0; i < cardCount; i++) {
            Rectangle r = cards[i];

            Color borderCol = new Color(0.80f, 0.82f, 0.88f, 1f);
            if (state == State.REVEAL) {
                if (isOdd[i]) borderCol = new Color(0.12f, 0.78f, 0.42f, 1f);
                else if (selected[i]) borderCol = new Color(0.92f, 0.25f, 0.32f, 1f);
            } else if (selected[i]) {
                borderCol = new Color(0.35f, 0.35f, 0.95f, 1f);
            }

            shapes.setColor(borderCol);
            shapes.rect(r.x - 4f, r.y - 4f, r.width + 8f, r.height + 8f);

            shapes.setColor(Color.WHITE);
            shapes.rect(r.x, r.y, r.width, r.height);

            if (state != State.SPINNING) {
                float cx = r.x + r.width / 2f;
                float cy = r.y + r.height / 2f;
                drawCardSymbol(i, cx, cy, baseCol, oddCol);
            }
        }

        int picked = 0;
        for (boolean b : selected) if (b) picked++;
        shapes.setColor(picked > 0 && state == State.PLAYING
            ? new Color(0.25f, 0.65f, 0.45f, 1f)
            : new Color(0.75f, 0.77f, 0.82f, 1f));
        shapes.rect(btnSubmit.x, btnSubmit.y, btnSubmit.width, btnSubmit.height);

        for (int i = 0; i < 3; i++) {
            shapes.setColor(i < lives ? new Color(0.93f, 0.24f, 0.38f, 1f) : new Color(0.82f, 0.82f, 0.86f, 1f));
            shapes.circle(WORLD_W - 55f - i * 38f, WORLD_H - 42f, 13f);
        }
    }

    private void drawCardSymbol(int idx, float cx, float cy, Color baseCol, Color oddCol) {
        boolean odd = isOdd[idx];
        float rad = 38f;

        if (!odd) {
            shapes.setColor(baseCol);
            drawBaseShape(baseSymbol, cx, cy, rad);
            return;
        }

        switch (categoryIndex) {
            case 0:
                shapes.setColor(oddCol);
                drawBaseShape((baseSymbol + 1) % 4, cx, cy, rad);
                break;
            case 1:
                shapes.setColor(oddCol);
                shapes.triangle(cx, cy - rad, cx - rad, cy + rad, cx + rad, cy + rad);
                break;
            case 2:
                shapes.setColor(baseCol);
                drawBaseShape(baseSymbol, cx, cy, rad);
                shapes.setColor(Color.DARK_GRAY);
                shapes.circle(cx - 12f, cy, 6f);
                shapes.circle(cx + 12f, cy, 6f);
                break;
            case 3:
                shapes.setColor(oddCol);
                shapes.circle(cx, cy, rad + 10f);
                shapes.setColor(Color.WHITE);
                shapes.circle(cx, cy, rad + 4f);
                shapes.setColor(baseCol);
                drawBaseShape(baseSymbol, cx, cy, rad * 0.85f);
                break;
            case 4:
                shapes.setColor(baseCol);
                drawBaseShape(baseSymbol, cx, cy, rad);
                shapes.setColor(Color.BLACK);
                shapes.rect(cx - rad, cy - 4f, rad * 2f, 8f);
                break;
            case 5:
                shapes.setColor(baseCol);
                drawBaseShape(baseSymbol, cx, cy, rad);
                shapes.setColor(oddCol);
                shapes.circle(cx + rad, cy + rad, 11f);
                break;
            case 6:
                shapes.setColor(oddCol);
                drawBaseShape(baseSymbol, cx, cy, rad * 1.32f);
                break;
            default:
                shapes.setColor(oddCol);
                drawBaseShape(baseSymbol, cx, cy, rad);
                break;
        }
    }

    private void drawBaseShape(int type, float cx, float cy, float r) {
        switch (type) {
            case 0: shapes.circle(cx, cy, r); break;
            case 1: shapes.triangle(cx, cy + r, cx - r, cy - r * 0.85f, cx + r, cy - r * 0.85f); break;
            case 2: shapes.rect(cx - r * 0.85f, cy - r * 0.85f, r * 1.7f, r * 1.7f); break;
            default:
                shapes.rect(cx - r, cy - 6f, r * 2f, 12f);
                shapes.rect(cx - 6f, cy - r, 12f, r * 2f);
                break;
        }
    }

    private void drawPlayText() {
        String roundLabel = (mode == Mode.TEN_ROUNDS) ? ("ROUND " + round + "/" + maxRounds) : ("ROUND " + round);
        font.setColor(Color.DARK_GRAY);
        font.draw(batch, roundLabel + "   LV " + level + "   SCORE " + score, 32f, WORLD_H - 28f);

        font.setColor(new Color(0.24f, 0.20f, 0.58f, 1f));
        String status = (state == State.SPINNING)
            ? ("SPINNING: " + CATEGORIES[categoryIndex])
            : ("CAT: " + CATEGORIES[categoryIndex] + "  (" + oddTargetCount + " ODD)");
        drawCentered(font, status, WORLD_W / 2f, WORLD_H - 76f);

        if (state == State.REVEAL) {
            font.setColor(lastCorrect ? new Color(0.10f, 0.65f, 0.35f, 1f) : new Color(0.85f, 0.20f, 0.28f, 1f));
            drawCentered(font, lastCorrect ? "CORRECT! GREEN = ODD" : "WRONG! -1 LIFE (GREEN = ODD)", WORLD_W / 2f, 114f);
        }

        font.setColor(Color.WHITE);
        drawCentered(font, "SUBMIT", btnSubmit.x + btnSubmit.width / 2f, btnSubmit.y + 36f);
    }

    private void drawSummaryShapes() {
        shapes.setColor(Color.WHITE);
        shapes.rect(WORLD_W * 0.2f, WORLD_H * 0.18f, WORLD_W * 0.6f, WORLD_H * 0.65f);

        shapes.setColor(new Color(0.35f, 0.35f, 0.95f, 1f));
        shapes.rect(btnRetry.x, btnRetry.y, btnRetry.width, btnRetry.height);
    }

    private void drawSummaryText() {
        bigFont.setColor(Color.DARK_GRAY);
        drawCentered(bigFont, "SUMMARY", WORLD_W / 2f, WORLD_H * 0.72f);

        font.setColor(Color.BLACK);
        drawCentered(font, "SCORE: " + score + "   |   LV: " + level, WORLD_W / 2f, WORLD_H * 0.56f);
        drawCentered(font, "CORRECT ROUNDS: " + correctCount + " / " + round, WORLD_W / 2f, WORLD_H * 0.47f);
        drawCentered(font, lives <= 0 ? "OUT OF LIVES" : "COMPLETED", WORLD_W / 2f, WORLD_H * 0.38f);

        font.setColor(Color.WHITE);
        drawCentered(font, "BACK TO MENU", btnRetry.x + btnRetry.width / 2f, btnRetry.y + 38f);
    }

    private void drawCentered(BitmapFont f, String text, float cx, float cy) {
        layout.setText(f, text);
        f.draw(batch, text, cx - layout.width / 2f, cy);
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }

    @Override
    public void dispose() {
        shapes.dispose();
        batch.dispose();
        font.dispose();
        bigFont.dispose();
        if (menuScreenTex != null) menuScreenTex.dispose();
        if (bgm != null) bgm.dispose();
        if (clickSfx != null) clickSfx.dispose();
        if (correctSfx != null) correctSfx.dispose();
        if (wrongSfx != null) wrongSfx.dispose();
    }
}
