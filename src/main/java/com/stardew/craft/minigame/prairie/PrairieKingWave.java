package com.stardew.craft.minigame.prairie;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/** The co-op opening wave from Abigail's console. Coordinates use the original 48-pixel tile and 60 Hz clock. */
public final class PrairieKingWave {
    public static final int TILE = 48, SIZE = 16 * TILE;
    private static final int WAVE = 80 * 60;
    public static class Sprite {
        public int x, y;
        Sprite(int x, int y) {
            this.x = x;
            this.y = y;
        }
    }
    public static final class Cowboy extends Sprite {
        public int facing = 2, walkFrame, invincible, dead;
        public boolean aiming, walking;
        private int cooldown;
        Cowboy(int x, int y) {
            super(x, y);
        }
    }
    public static final class Orc extends Sprite {
        private int wanderX, wanderY, stuck;
        private boolean wanders, horizontalFirst;
        Orc(int x, int y, Random random) {
            super(x, y);
            wanders = random.nextFloat() < .25;
            wanderX = (2 + random.nextInt(12)) * TILE;
            wanderY = (2 + random.nextInt(12)) * TILE;
            horizontalFirst = random.nextBoolean();
        }
    }
    public static final class Bullet extends Sprite {
        final int dx, dy;
        Bullet(int x, int y, int dx, int dy) {
            super(x, y);
            this.dx = dx;
            this.dy = dy;
        }
    }
    public static final class Drop extends Sprite {
        public final int kind;
        public int remaining = 450;
        Drop(int x, int y, int kind) {
            super(x, y);
            this.kind = kind;
        }
    }
    public static final class Burst extends Sprite {
        public final boolean orc;
        public int remaining;
        Burst(int x, int y, boolean orc) {
            super(x, y);
            this.orc = orc;
            remaining = orc ? 629 : 36;
        }
    }
    public final Cowboy player = new Cowboy(384, 384), abigail = new Cowboy(432, 384);
    public final List<Orc> orcs = new ArrayList<>();
    public final List<Bullet> bullets = new ArrayList<>();
    public final List<Drop> drops = new ArrayList<>();
    public final List<Burst> bursts = new ArrayList<>();
    public final int[][] tiles = new int[16][16];
    public int remaining = WAVE, lives = 3, coins, frame, held = -1;
    public int speech, expression, speechTicks;
    public boolean finished, won;
    private final Random random;
    private final Consumer<String> sound;
    private final int[] queue = new int[4], effects = new int[11];
    private int ready = 390, ending, confusion, pickupLock;
    private Orc target;
    public Sprite gopher;
    public int emerging;
    private int gopherDx, gopherDy;
    private boolean gopherAttempted;

    public PrairieKingWave(long seed, Consumer<String> sound) {
        this.random = new Random(seed);
        this.sound = sound;
        for (int x = 0; x < 16; x++)
            for (int y = 0; y < 16; y++) {
                boolean edge = x == 0 || y == 0 || x == 15 || y == 15;
                if (edge && (x < 7 || x > 9) && (y < 7 || y > 9))
                    tiles[x][y] = 5;
                else if (edge)
                    tiles[x][y] = random.nextDouble() < .15 ? 1 : 0;
                else if (x == 1 || y == 1 || x == 14 || y == 14)
                    tiles[x][y] = 2;
                else
                    tiles[x][y] = random.nextDouble() < .1 ? 4 : 3;
            }
    }

    public void step(int moveX, int moveY, int aimX, int aimY, boolean use) {
        if (finished)
            return;
        frame++;
        if (speechTicks > 0)
            speechTicks--;
        bursts.removeIf(b -> --b.remaining <= 0);
        if (ending > 0) {
            if (!won || speechTicks == 0)
                finished = --ending == 0;
            if (finished && !won) sound.accept("cowboy_monsterdie");
            return;
        }
        for (int i = 0; i < effects.length; i++)
            if (effects[i] > 0)
                effects[i]--;
        if (confusion > 0)
            confusion--;
        if (pickupLock > 0)
            pickupLock--;
        for (var c : List.of(player, abigail)) {
            if (c.invincible > 0)
                c.invincible--;
            if (c.dead > 0)
                c.dead--;
            if (c.cooldown > 0)
                c.cooldown--;
        }
        if (player.dead == 0) {
            if (use && held >= 0) {
                activate(held);
                held = -1;
            }
            control(player, abigail, moveX, moveY, aimX, aimY);
        }
        partner();
        if (ready > 0) {
            if (--ready == 0)
                say(11896, 7);
        } else if (player.dead == 0) {
            if (remaining > 0) {
                remaining--;
                if (remaining == WAVE / 2)
                    say(11897, 0);
                if (random.nextDouble() < .014 * (orcs.isEmpty() ? 2 : 1)) {
                    int group = 1;
                    while (group < 15 && random.nextDouble() < .4) group++;
                    queue[random.nextInt(4)] += group;
                }
            }
            spawn();
        }
        updateGopher();
        advanceBullets();
        advanceOrcs();
        pickups();
        if (remaining == 0 && orcs.isEmpty() && Arrays.stream(queue).sum() == 0 && ending == 0) {
            won = true;
            ending = 120;
            say(11898, 1);
        }
    }

    public boolean undead() {
        return effects[5] > 0;
    }
    public boolean playingMusic() {
        return ready == 0 && remaining > 0 && player.dead == 0 && ending == 0;
    }
    public boolean showControls() {
        return ready > 0;
    }
    public int fadeTicks() {
        return ending;
    }

    private void say(int id, int face) {
        if (speechTicks == 0) {
            speech = id;
            expression = face;
            speechTicks = 360;
        }
    }

    private static int facing(int dx, int dy) {
        if (dy < 0)
            return 0;
        if (dy > 0)
            return 2;
        return dx > 0 ? 1 : 3;
    }

    private void control(Cowboy c, Cowboy other, int mx, int my, int ax, int ay) {
        c.walking = mx != 0 || my != 0;
        c.aiming = ax != 0 || ay != 0;
        int speed = mx != 0 && my != 0 ? 2 : 3;
        if (c == player && effects[6] > 0)
            speed = (int) (speed * 1.5);
        if (c.walking) {
            if (c.walkFrame++ % 12 == 0)
                sound.accept("cowboy_footstep");
            move(c, other, mx * speed, 0);
            move(c, other, 0, my * speed);
            c.facing = facing(mx, my);
        }
        if (!c.aiming)
            return;
        c.facing = facing(ax, ay);
        if (c.cooldown > 0)
            return;
        if (c == player && effects[2] > 0) {
            for (int dx = -1; dx <= 1; dx++)
                for (int dy = -1; dy <= 1; dy++)
                    if (dx != 0 || dy != 0)
                        fire(c, dx, dy);
        } else
            fire(c, ax, ay);
        c.cooldown = c == player && effects[3] > 0 ? 5 : 18;
        sound.accept("cowboy_gunshot");
    }

    private void move(Cowboy c, Cowboy other, int dx, int dy) {
        int x = c.x + dx, y = c.y + dy;
        if (passable(x + 12, y + 12, 24, false)
            && (other.dead > 0 || !overlaps(x + 12, y + 12, 24, other.x + 12, other.y + 12, 24))) {
            c.x = x;
            c.y = y;
        }
    }

    private boolean passable(int x, int y, int width, boolean monster) {
        if (x < 0 || y < 0 || x + width > SIZE || y + width > SIZE)
            return false;
        for (int tx = x / TILE; tx <= (x + width - 1) / TILE; tx++)
            for (int ty = y / TILE; ty <= (y + width - 1) / TILE; ty++) {
                int tile = tiles[tx][ty];
                if (tile == 5 || (!monster && tile <= 1))
                    return false;
            }
        return true;
    }

    private static boolean overlaps(int x, int y, int side, int ox, int oy, int other) {
        return x < ox + other && ox < x + side && y < oy + other && oy < y + side;
    }

    private void fire(Cowboy c, int dx, int dy) {
        int speed = dx != 0 && dy != 0 ? 5 : 8;
        int x = c.x + 24 + 16 * dx, y = c.y + 18 + (dy < 0 ? -22 : dy > 0 ? 10 : -6);
        bullets.add(new Bullet(x, y, dx * speed, dy * speed));
        if (c == player && effects[7] > 0) {
            bullets.add(new Bullet(x, y, dx * speed - 2 * dy, dy * speed + 2 * dx));
            bullets.add(new Bullet(x, y, dx * speed + 2 * dy, dy * speed - 2 * dx));
        }
    }

    private void partner() {
        if (abigail.dead > 0)
            return;
        if (frame % 30 == 1) {
            target = null;
            double best = Double.POSITIVE_INFINITY;
            for (var orc : orcs) {
                double score = partnerRange(orc);
                if (target == null || score < best) {
                    best = score;
                    target = orc;
                }
            }
        }
        int mx = 0, my = 0, ax = 0, ay = 0;
        if (target != null) {
            int dx = target.x - abigail.x, dy = target.y - abigail.y;
            if (partnerRange(target) < 3 * TILE) {
                ax = Integer.signum(dx);
                ay = Integer.signum(dy);
                mx = -ax;
                my = -ay;
            } else {
                ax = Math.abs(dx) > 3 ? Integer.signum(dx) : 0;
                ay = Math.abs(dy) > 3 ? Integer.signum(dy) : 0;
                if (Math.abs(dx) > Math.abs(dy) && Math.abs(dy) > 4) my = ay;
                else if (Math.abs(dx) > 4) mx = ax;
            }
        }
        control(abigail, player, mx, my, ax, ay);
        if (abigail.walking && pickupLock == 0) {
            drops.removeIf(drop -> overlaps(abigail.x + 12, abigail.y + 12, 24, drop.x, drop.y, TILE));
        }
    }

    // AbigailGame.updateAbigail subtracts the squared vertical offset. A negative radicand
    // deliberately fails the comparison, including when the first candidate remains selected.
    private double partnerRange(Orc orc) {
        double dx = orc.x - abigail.x, dy = orc.y - abigail.y;
        return Math.sqrt(dx * dx - dy * dy);
    }

    private static double distance(Sprite one, Sprite two) {
        return Math.hypot(one.x - two.x, one.y - two.y);
    }

    private void spawn() {
        for (int side = 0; side < 4; side++) {
            if (queue[side] == 0)
                continue;
            for (int i = 7; i <= 9; i++) {
                int x = switch (side) {
                    case 1 -> 15;
                    case 3 -> 0;
                    default -> i;
                };
                int y = switch (side) {
                    case 0 -> 0;
                    case 2 -> 15;
                    default -> i;
                };
                if (random.nextBoolean() && !occupied(x * TILE, y * TILE, null)) {
                    orcs.add(new Orc(x * TILE, y * TILE, random));
                    queue[side]--;
                    break;
                }
            }
        }
    }

    private boolean occupied(int x, int y, Orc except) {
        for (Orc m : orcs)
            if (m != except && overlaps(x, y, TILE, m.x, m.y, TILE))
                return true;
        return false;
    }

    private void advanceOrcs() {
        if (player.dead > 0 || confusion > 0)
            return;
        for (int i = orcs.size() - 1; i >= 0; i--) {
            Orc m = orcs.get(i);
            var chase = abigail.dead == 0 && distance(m, abigail) < distance(m, player) ? abigail : player;
            if (m.wanders && Math.abs(m.x - m.wanderX) + Math.abs(m.y - m.wanderY) < 4)
                m.wanders = false;
            int tx = m.wanders ? m.wanderX : chase.x, ty = m.wanders ? m.wanderY : chase.y;
            if (gopher != null && emerging == 0) {
                tx = gopher.x;
                ty = gopher.y;
            }
            int dx = tx - m.x, dy = ty - m.y;
            boolean horizontal = m.horizontalFirst ? Math.abs(dx) > Math.abs(dy) : Math.abs(dy) < 3 && dx != 0;
            int sx = Integer.signum(dx) * 2, sy = Integer.signum(dy) * 2;
            if (effects[5] > 0) {
                sx = -sx;
                sy = -sy;
            }
            if (!(horizontal ? walkOrc(m, sx, 0) || walkOrc(m, 0, sy) : walkOrc(m, 0, sy) || walkOrc(m, sx, 0))) {
                if (++m.stuck > 20) {
                    m.horizontalFirst = !m.horizontalFirst;
                    m.stuck = 0;
                    m.wanders = false;
                }
            }
            if (player.invincible == 0 && overlaps(m.x, m.y, TILE, player.x + 12, player.y + 12, 24)) {
                if (effects[5] > 0) {
                    orcs.remove(i);
                    bursts.add(new Burst(m.x, m.y, true));
                    continue;
                }
                death();
                return;
            }
            if (abigail.invincible == 0 && overlaps(m.x, m.y, TILE, abigail.x + 12, abigail.y + 12, 24)) {
                bursts.add(new Burst(abigail.x, abigail.y, false));
                abigail.dead = 180;
                abigail.invincible = 240;
                abigail.x = 384;
                abigail.y = 384;
                if (overlaps(396, 396, 24, player.x + 12, player.y + 12, 24))
                    abigail.x = player.x + 38;
                say(random.nextBoolean() ? 11901 : 11902, 5);
                sound.accept("cowboy_monsterdie");
            }
        }
    }

    private boolean walkOrc(Orc m, int dx, int dy) {
        int x = m.x + dx, y = m.y + dy;
        if ((dx == 0 && dy == 0) || !passable(x, y, TILE, true) || occupied(x, y, m))
            return false;
        m.x = x;
        m.y = y;
        m.stuck = 0;
        return true;
    }

    private void advanceBullets() {
        for (int i = bullets.size() - 1; i >= 0; i--) {
            Bullet b = bullets.get(i);
            b.x += b.dx;
            b.y += b.dy;
            if (b.x < 0 || b.x >= SIZE || b.y < 0 || b.y >= SIZE) {
                bullets.remove(i);
                continue;
            }
            for (int j = orcs.size() - 1; j >= 0; j--) {
                Orc m = orcs.get(j);
                if (!overlaps(b.x, b.y, 12, m.x, m.y, TILE))
                    continue;
                orcs.remove(j);
                bullets.remove(i);
                bursts.add(new Burst(m.x, m.y, true));
                int item = loot();
                if (item >= 0)
                    drops.add(new Drop(m.x, m.y, item));
                sound.accept("cowboy_monsterdie");
                break;
            }
        }
    }

    private int loot() {
        if (random.nextDouble() < .05)
            return random.nextDouble() < .01 ? 1 : 0;
        if (random.nextDouble() >= .05)
            return -1;
        if (random.nextDouble() < .15)
            return 6 + random.nextInt(2);
        if (random.nextDouble() < .07)
            return 10;
        int kind = 2 + random.nextInt(8);
        return kind == 5 && random.nextDouble() < .4 ? 2 + random.nextInt(8) : kind;
    }

    private void updateGopher() {
        if (gopher == null) {
            if (gopherAttempted || remaining <= 420 || remaining >= 3000 || orcs.size() <= 6
                || random.nextDouble() >= .0004)
                return;
            gopherAttempted = true;
            for (int i = 0; i < 10; i++) {
                int x = random.nextInt(SIZE), y = random.nextInt(SIZE);
                if (!passable(x, y, TILE, false) || occupied(x, y, null) || Math.abs(x - player.x) < 6 * TILE
                    || Math.abs(y - player.y) < 6 * TILE || Math.abs(x - SIZE / 2) < 4 * TILE
                    || Math.abs(y - SIZE / 2) < 4 * TILE)
                    continue;
                gopher = new Sprite(x, y);
                emerging = 82;
                boolean horizontal = Math.abs(x - SIZE / 2) > Math.abs(y - SIZE / 2);
                gopherDx = horizontal ? 2 * Integer.signum(SIZE / 2 - x) : 0;
                gopherDy = horizontal ? 0 : 2 * Integer.signum(SIZE / 2 - y);
                break;
            }
        } else if (emerging > 0) {
            emerging--;
            if (emerging == 58 || emerging == 0)
                sound.accept("cowboy_gopher");
        } else {
            gopher.x += gopherDx;
            gopher.y += gopherDy;
            orcs.removeIf(m -> {
                if (!overlaps(m.x, m.y, TILE, gopher.x, gopher.y, TILE))
                    return false;
                bursts.add(new Burst(m.x, m.y, true));
                sound.accept("cowboy_monsterdie");
                return true;
            });
            if (gopher.x < 0 || gopher.y < 0 || gopher.x > SIZE || gopher.y > SIZE)
                gopher = null;
        }
    }

    private void pickups() {
        for (int i = drops.size() - 1; i >= 0; i--) {
            var d = drops.get(i);
            if (--d.remaining <= 0) {
                drops.remove(i);
                continue;
            }
            if (player.dead > 0 || pickupLock > 0 || !overlaps(player.x + 12, player.y + 12, 24, d.x, d.y, TILE))
                continue;
            drops.remove(i);
            if (d.kind <= 1) {
                coins += d.kind == 0 ? 1 : 5;
                sound.accept("cowboy_coin");
            } else if (d.kind == 8) {
                lives++;
                sound.accept("cowboy_powerup");
            } else {
                if (held >= 0) {
                    drops.add(new Drop(player.x, player.y, held));
                    pickupLock = 25;
                }
                held = d.kind;
                sound.accept("cowboy_powerup");
            }
        }
    }

    private void activate(int id) {
        switch (id) {
            case 4 -> {
                for (var m : orcs) bursts.add(new Burst(m.x, m.y, true));
                orcs.clear();
                sound.accept("cowboy_explosion");
            }
            case 9 -> {
                for (int i = 0; i < 10; i++) {
                    int x = TILE + random.nextInt(SIZE - 2 * TILE), y = TILE + random.nextInt(SIZE - 2 * TILE);
                    if (Math.abs(x - player.x) < 8 || Math.abs(y - player.y) < 8 || !passable(x, y, TILE, false)
                        || occupied(x, y, null))
                        continue;
                    player.x = x;
                    player.y = y;
                    confusion = 240;
                    player.invincible = 240;
                    sound.accept("cowboy_powerup");
                    break;
                }
            }
            case 10 -> {
                for (int k : new int[] {7, 3, 6}) activate(k);
                for (int i = 0; i < effects.length; i++) effects[i] *= 2;
            }
            case 2, 3, 7 -> {
                player.cooldown = 0;
                effects[id] = 720;
                sound.accept("cowboy_gunload");
            }
            case 5 -> effects[5] = 600;
            default -> {
                effects[id] = 600;
                sound.accept("cowboy_powerup");
            }
        }
    }

    private void death() {
        bursts.add(new Burst(player.x, player.y, false));
        orcs.clear();
        drops.clear();
        Arrays.fill(queue, 0);
        Arrays.fill(effects, 0);
        gopher = null;
        gopherAttempted = false;
        remaining = Math.min(WAVE, remaining + 600);
        ready = 240;
        lives--;
        player.x = 7 * TILE;
        player.y = 8 * TILE;
        player.dead = 180;
        player.invincible = 300;
        if (overlaps(player.x + 12, player.y + 12, 24, abigail.x + 12, abigail.y + 12, 24)) {
            player.x -= 72;
            abigail.dead = 180;
        }
        sound.accept("cowboy_dead");
        if (lives < 0)
            ending = 165;
    }
}
