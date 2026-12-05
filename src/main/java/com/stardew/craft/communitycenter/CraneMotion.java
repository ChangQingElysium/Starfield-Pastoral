package com.stardew.craft.communitycenter;

/** Coordinates in the cabinet's authored pixel space. Both simulation and rendering use this clock. */
public record CraneMotion(int stage, long start, float lockedX, float lockedZ, int target, CraneBoard bed) {
    public static final int IDLE=0, ACROSS=1, DEPTH=2, LOWER=3, CYCLE=112;
    public static final float HOME_X=8, HOME_Z=8, CHUTE_X=.5f, CHUTE_Z=4;
    public static final CraneMotion REST=new CraneMotion(IDLE,0,HOME_X,HOME_Z,-1,CraneBoard.legacy(7));
    public static final int LARGE_BEAR = 0; // The original cabinet already used the blue bear for prize zero.
    // Prize IDs are persisted in slot arrays and in uncollected PrizeN records.
    public static final int PALM=3, SPRING_BASKET=4, WALL_PUMPKIN=5, WINTER_TREE=6;
    public static final float BASKET_SCALE=.19f;
    public static final float PALM_SCALE=.095f;
    public record Grip(float x,float z,float depth,float angle,float bedX,float bedZ) {
        private static Grip contact(float scale, float centerX, float left, float right, float height) {
            double angle = Math.asin(((right - left) * scale - 5) / (2 * Math.hypot(3, 1.5))) + Math.atan(.5);
            float depth = (float)(11 - height * scale - 3 * Math.cos(angle) - 1.5 * Math.sin(angle));
            return new Grip(((left + right) / 2 - centerX) * scale, 4, depth, (float)Math.toDegrees(angle), 0, 4);
        }

        Grip atScale(float scale,float slotX,float slotZ,boolean blueBear) {
            // Recover the measured cross section from the original prize-specific grip table.
            double old=Math.toRadians(angle);
            double span=blueBear ? 4.08 : 5+2*(3*Math.sin(old)-1.5*Math.cos(old));
            double height=blueBear ? 1.19157 : 11-depth-3*Math.cos(old)-1.5*Math.sin(old);
            // New yoke pins are 7.08 apart; the supporting toe is 5 below and 1.5 inward.
            double closed=Math.asin((span*scale-7.08)/(2*Math.hypot(5,1.5)))+Math.atan(.3);
            float payout=(float)(22-height*scale-5*Math.cos(closed)-1.5*Math.sin(closed));
            return new Grip(slotX+(x-bedX)*scale,slotZ+(blueBear ? 0 : z-bedZ)*scale,payout,
                    (float)Math.toDegrees(closed),slotX,slotZ);
        }
    }
    private static final Grip[] GRIPS={
            new Grip(0,4.186f,5.60f,29.86f,0,4),
            new Grip(7,5.977f,4.45f,-3.69f,7,6),
            new Grip(12,14.607f,5.25f,23.57f,12,14),
            new Grip(1,13,5.5984f,-17.5251f,1,13),
            new Grip(1,13,6.23f,2.65f,1,13),
            new Grip(1,13,5.89f,18.69f,1,13),
            new Grip(1,13,6.44f,8.68f,1,13)
    };
    private static final Grip EMPTY=new Grip(HOME_X,HOME_Z,14,10,HOME_X,HOME_Z);
    // IDs 7 through 14 are persisted in paid boards and uncollected PrizeN records.
    public static final int FIRST_POSTER = 7;
    public static final int FUTAN_BEAR = 15;
    public static final int FUTAN_RABBIT = 16;
    public static final int FIRST_SMALL_PLUSH = 17;
    public static final int DRIED_FLOWERS = FIRST_SMALL_PLUSH + com.stardew.craft.block.decor.SmallJunimoPlushBlock.STYLES;
    public static final int RED_CANE = DRIED_FLOWERS + 1, LONG_CACTUS = RED_CANE + 1, LONG_PALM = LONG_CACTUS + 1;
    public static final int FESTIVE_TREE = LONG_PALM + 1, GREEN_CANE = FESTIVE_TREE + 1;
    public static final int GREEN_CANES = GREEN_CANE + 1, RED_CANES = GREEN_CANES + 1, MIXED_CANES = RED_CANES + 1;
    public static final int FLAMINGO = MIXED_CANES + 1, SEASONAL_DECOR = FLAMINGO + 1;
    public static final int PLANT_A = SEASONAL_DECOR + 1, PLANT_B = PLANT_A + 1, PLANT_C = PLANT_B + 1, PLANT_D = PLANT_C + 1;
    public static final int GRAVE_STONE = PLANT_D + 1;
    public static final int HARVEST_PUMPKIN = GRAVE_STONE + 1;
    public static final int GREEN_SERPENT = HARVEST_PUMPKIN + 1, PURPLE_SERPENT = GREEN_SERPENT + 1;
    public static final int JADE_PLANT = PURPLE_SERPENT + 1, OPAL_CACTUS = JADE_PLANT + 1, HOUSE_PLANT = OPAL_CACTUS + 1;
    public static final int DINO_EGG = HOUSE_PLANT + 1, OMNI_GEODES = DINO_EGG + 1, FARM_TOTEMS = OMNI_GEODES + 1;
    public static final int MEGA_BOMBS = FARM_TOTEMS + 1, BONUS_TICKET = MEGA_BOMBS + 1;
    public static final int WUMBUS_STATUE = BONUS_TICKET + 1;
    public static final int BOBO_STATUE = WUMBUS_STATUE + 1;
    public static final int PRIZES = BOBO_STATUE + 1;
    public static boolean isBonus(int prize) { return prize >= DINO_EGG && prize <= BONUS_TICKET; }
    public static final float PARCEL_WIDTH_SCALE = .27f;
    private static final Grip BONUS_PARCEL = Grip.contact(PARCEL_WIDTH_SCALE, 8, .85714f, 15.14286f, 5);

    public static final float HOUSE_PLANT_SCALE = .245f;
    private static final Grip SQUARE_POT = Grip.contact(HOUSE_PLANT_SCALE, 8, 3, 13, 5.5f);
    private static final Grip BOWL = Grip.contact(HOUSE_PLANT_SCALE, 8, 4, 12, 4.5f);
    public static final float SERPENT_SCALE = .16f;
    // The two cap ends, above the face and clear of the projecting snout.
    private static final Grip SERPENT_GRIP = Grip.contact(SERPENT_SCALE, 8, 4, 12, 33);
    public static final float HARVEST_PUMPKIN_SCALE = .23f;
    // Across the two outer lobes at y=15, ten units above the foot. Ignore the rear hanger.
    private static final Grip HARVEST_PUMPKIN_GRIP = Grip.contact(HARVEST_PUMPKIN_SCALE, 8, 0, 16, 10);
    public static final float MOVIE_STATUE_SCALE = .32f;
    // The held model is exported at 40% of the full furniture dimensions.
    private static final Grip WUMBUS_STATUE_GRIP = Grip.contact(MOVIE_STATUE_SCALE * .4f, 16, 12.5f, 22.5f, 34);
    private static final Grip BOBO_STATUE_GRIP = Grip.contact(MOVIE_STATUE_SCALE * .4f, 16, 12, 20, 35);
    public static final float GRAVE_STONE_SCALE = .28f;
    // The upright slab spans x=3..13 at y=12. The cap and plinth are outside this slice.
    private static final Grip GRAVE_STONE_GRIP = Grip.contact(GRAVE_STONE_SCALE, 8, 3, 13, 12);

    /** Display scale and horizontal jaw contact measured on the existing spring model, in model pixels. */
    public record GardenModel(float scale, float centerX, float centerZ, Grip grip) {
        private GardenModel(float scale, float centerX, float centerZ, float left, float right, float height) {
            this(scale, centerX, centerZ, Grip.contact(scale, centerX, left, right, height));
        }
    }

    private static final GardenModel[] GARDEN = {
            new GardenModel(.15f, 7, 8, .256f, 13.622f, 15), // Flamingo body
            new GardenModel(.19f, 8, 8, 1, 15, 14),         // Seasonal decor planter
            new GardenModel(.25f, 8, 8, 3, 13, 7),
            new GardenModel(.21f, 8, 8, 2, 14, 11),
            new GardenModel(.15f, 8, 8, 1, 15, 7),
            new GardenModel(.185f, 8, 8, 1, 15, 7)
    };

    public static GardenModel gardenModel(int prize) {
        return prize >= FLAMINGO && prize <= PLANT_D ? GARDEN[prize - FLAMINGO] : null;
    }
    public static final float FESTIVE_TREE_SCALE = .094f;
    public static final float LONG_PALM_SCALE = .089f;
    public static final float CACTUS_SCALE = .115f;
    public static boolean isSmallPlush(int index) {
        return index >= FIRST_SMALL_PLUSH && index < DRIED_FLOWERS;
    }
    public static boolean isPoster(int index) {
        return index >= FIRST_POSTER && index < FIRST_POSTER + com.stardew.craft.block.decor.FramedMoviePosterBlock.FILMS;
    }
    // Grips are calibrated at the original display size. Each slot translates and scales that contact.
    private static final Grip POSTER = new Grip(0, 4, 5.79f, 13.69f, 0, 4);

    // Grip the belly just forward of the angled arms; the ears do not carry the prize.
    private static final Grip FIGURINE = new Grip(0, 3.664f, 6.322f, 10.432f, 0, 4);
    private static final Grip LOP = new Grip(0.000f, 2.561f, 4.660f, 10.290f, 0, 4);
    private static final Grip SMALL_PLUSH = new Grip(0, 3.688f, 5.160f, 18.424f, 0, 4);
    private static final Grip DRIED_FLOWERS_GRIP = new Grip(0, 4, 6.466f, -5.942f, 0, 4);
    private static final Grip RED_CANE_GRIP = new Grip(0, 4, 3.308f, 5.602f, 0, 4);
    // Contact the two exposed shaft faces at authored height 31.5.
    private static final Grip CACTUS_GRIP = new Grip(-.109f, 4, 4.672f, -9.668f, 0, 4);
    // Exposed shaft beneath the drooping crown, at authored height 41.
    private static final Grip LONG_PALM_GRIP = new Grip(0, 4, 4.952f, -17.775f, 0, 4);
    // The tree is held at height 39 of its 52-unit geometry. Sets travel in a shallow gift carton.
    private static final Grip FESTIVE_TREE_GRIP = new Grip(0, 4, 4.904f, -17.010f, 0, 4);
    private static final Grip GIFT_CARTON_GRIP = new Grip(0, 4, 6.595f, 16.756f, 0, 4);

    public static boolean isWinterDisplayPrize(int index) {
        return index == RED_CANE || index >= FESTIVE_TREE && index <= MIXED_CANES;
    }

    public static Grip grip(int index) {
        if (index < 0) return EMPTY;
        if (isBonus(index)) return BONUS_PARCEL;
        var garden = gardenModel(index);
        if (garden != null) return garden.grip();
        if (index == JADE_PLANT || index == OPAL_CACTUS) return SQUARE_POT;
        if (index == HOUSE_PLANT) return BOWL;
        if (index == FUTAN_BEAR) return FIGURINE;
        if (index == FUTAN_RABBIT) return LOP;
        if (index == GREEN_SERPENT || index == PURPLE_SERPENT) return SERPENT_GRIP;
        if (index == HARVEST_PUMPKIN) return HARVEST_PUMPKIN_GRIP;
        if (index == WUMBUS_STATUE) return WUMBUS_STATUE_GRIP;
        if (index == BOBO_STATUE) return BOBO_STATUE_GRIP;
        if (index == GRAVE_STONE) return GRAVE_STONE_GRIP;
        if (index == DRIED_FLOWERS) return DRIED_FLOWERS_GRIP;
        if (index == LONG_PALM) return LONG_PALM_GRIP;
        if (index == LONG_CACTUS) return CACTUS_GRIP;
        if (index == RED_CANE || index == GREEN_CANE) return RED_CANE_GRIP;
        if (index == FESTIVE_TREE) return FESTIVE_TREE_GRIP;
        if (index >= GREEN_CANES && index <= MIXED_CANES) return GIFT_CARTON_GRIP;
        if (isSmallPlush(index)) return SMALL_PLUSH;
        return isPoster(index) ? POSTER : GRIPS[index];
    }
    public record Position(float x,float z) {}
    // The rear belt has two straight runs and semicircular returns. The motor holds
    // during lowering, so the booked slot stays under the claw until its load clears.
    public Position beltPoint(float age,double phase) {
        double length=24+3*Math.PI;
        double fraction=(Math.floorMod(start,CYCLE)+(stage==LOWER ? Math.max(0,age-CYCLE) : age))/((double)CYCLE)+phase;
        double d=(fraction-Math.floor(fraction))*length;
        if (d<12) return new Position(2+(float)d,11.5f);
        d-=12;
        if (d<1.5*Math.PI) return new Position(14+(float)(1.5*Math.sin(d/1.5)),13-(float)(1.5*Math.cos(d/1.5)));
        d-=1.5*Math.PI;
        if (d<12) return new Position(14-(float)d,14.5f);
        d-=12;
        return new Position(2-(float)(1.5*Math.sin(d/1.5)),13+(float)(1.5*Math.cos(d/1.5)));
    }
    public Grip slotGrip(int slot,float age) {
        var grip=bed.grip(slot);
        if (!bed.onBelt(slot)) return grip;
        double phase=bed.slots().size()==4 ? (slot==1 ? .76 : .38) : (slot-6)/5.0;
        var pos=beltPoint(age,phase);
        return new Grip(pos.x+grip.x-grip.bedX,pos.z+grip.z-grip.bedZ,grip.depth-1,grip.angle,pos.x,pos.z);
    }
    public static final float CATCH_RADIUS = 1.85f;

    public int catchAt(float x,float z,float age) {
        int best=-1;
        double radius=(double) CATCH_RADIUS*CATCH_RADIUS;
        for (int i=0;i<bed.slots().size();i++) {
            if (bed.prize(i)<0) continue;
            var grip=slotGrip(i,age);
            double d=(x-grip.x)*(x-grip.x)+(z-grip.z)*(z-grip.z);
            if (d<=radius) { best=i; radius=d; }
        }
        return best;
    }
    private static float sweep(float age,float home,float low,float high) {
        float span=high-low;
        return high-Math.abs(((home-low+age*.19f)%(2*span))-span);
    }
    public static float ramp(float time,float from,float to) {
        float t=com.stardew.craft.port.PortJava.clamp((time-from)/(to-from),0f,1f);
        return t*t*(3-2*t);
    }
    public record Pose(float x,float z,float down,float curl,float toyX,float toyY,float toyZ,float gate) {}
    public Pose pose(float age) {
        age=Math.max(0,age);
        float x=stage==ACROSS ? sweep(age,HOME_X,-.65f,16.25f) : lockedX;
        float z=stage==DEPTH ? sweep(age,HOME_Z,1,14.8f) : lockedZ;
        if (stage!=LOWER) return new Pose(x,z,0,0,0,0,0,0);
        var grip=slotGrip(target,age);
        float lower=ramp(age,0,20), lift=ramp(age,31,51);
        float open=ramp(age,78,85), fall=com.stardew.craft.port.PortJava.clamp((age-84)/12f,0f,1f), home=ramp(age,96,CYCLE);
        // The pads settle onto the toy before the winch takes its weight.
        if (target>=0) {
            x+=(grip.x-x)*lower;
            z+=(grip.z-z)*lower;
        }
        float dx=(CHUTE_X-(target<0 ? x : grip.bedX))*ramp(age,63,77);
        float dz=(CHUTE_Z-(target<0 ? z : grip.bedZ))*ramp(age,51,63);
        float cx=x+dx,cz=z+dz;
        return new Pose(cx+(HOME_X-cx)*home,cz+(HOME_Z-cz)*home,grip.depth*(lower-lift),
                (22.5f-grip.angle)*(ramp(age,20,30)-open),dx,grip.depth*lift-(grip.depth+12+(bed.onBelt(target)?1:0))*fall*fall,dz,
                target<0 ? 0 : 75*ramp(age,65,78));
    }
}
