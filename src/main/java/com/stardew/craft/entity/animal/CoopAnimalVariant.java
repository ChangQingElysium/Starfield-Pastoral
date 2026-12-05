package com.stardew.craft.entity.animal;

public enum CoopAnimalVariant {
	WHITE_CHICKEN(
			"geo/entity/animal/white_hen_v2.geo.json",
			"animations/entity/animal/white_hen_v2.animation.json",
			"textures/entity/animal/white_hen_v2.png",
			"geo/entity/animal/yellow_chick.geo.json",
			"animations/entity/animal/yellow_chick.animation.json",
			"textures/entity/animal/yellow_chick.png"
	),
	GOLDEN_CHICKEN(
			"geo/entity/animal/golden_hen.geo.json",
			"animations/entity/animal/golden_hen.animation.json",
			"textures/entity/animal/golden_hen.png",
			"geo/entity/animal/golden_chick.geo.json",
			"animations/entity/animal/golden_chick.animation.json",
			"textures/entity/animal/golden_chick.png"
	),
	DUCK(
			"geo/entity/animal/duck_v2.geo.json",
			"animations/entity/animal/duck_v2.animation.json",
			"textures/entity/animal/duck_v2.png",
			"geo/entity/animal/duckling.geo.json",
			"animations/entity/animal/duckling.animation.json",
			"textures/entity/animal/duckling.png"
	),
	VOID_CHICKEN(
			"geo/entity/animal/void_hen.geo.json",
			"animations/entity/animal/void_hen.animation.json",
			"textures/entity/animal/void_hen.png",
			"geo/entity/animal/void_chick.geo.json",
			"animations/entity/animal/void_chick.animation.json",
			"textures/entity/animal/void_chick.png"
	),
	RABBIT(
			"geo/entity/animal/rabbit_v2.geo.json",
			"animations/entity/animal/rabbit_v2.animation.json",
			"textures/entity/animal/rabbit_v2.png",
			"geo/entity/animal/baby_rabbit_v2.geo.json",
			"animations/entity/animal/baby_rabbit_v2.animation.json",
			"textures/entity/animal/baby_rabbit_v2.png"
	),
	OSTRICH(
			"geo/entity/animal/ostrich_v2.geo.json",
			"animations/entity/animal/ostrich_v2.animation.json",
			"textures/entity/animal/ostrich_v2.png",
			"geo/entity/animal/baby_ostrich_v2.geo.json",
			"animations/entity/animal/baby_ostrich_v2.animation.json",
			"textures/entity/animal/baby_ostrich_v2.png"
	),
	DINOSAUR(
			"geo/entity/animal/dinosaur_v2.geo.json",
			"animations/entity/animal/dinosaur_v2.animation.json",
			"textures/entity/animal/dinosaur_v2.png",
			"geo/entity/animal/dinosaur_v2.geo.json",
			"animations/entity/animal/dinosaur_v2.animation.json",
			"textures/entity/animal/dinosaur_v2.png"
	),
	COW(
			"geo/entity/animal/white_cow_v2.geo.json",
			"animations/entity/animal/white_cow_v2.animation.json",
			"textures/entity/animal/white_cow_v2.png",
			"geo/entity/animal/white_calf_v2.geo.json",
			"animations/entity/animal/white_calf_v2.animation.json",
			"textures/entity/animal/white_calf_v2.png"
	),
	BROWN_COW(
			"geo/entity/animal/brown_cow_v2.geo.json",
			"animations/entity/animal/brown_cow_v2.animation.json",
			"textures/entity/animal/brown_cow_v2.png",
			"geo/entity/animal/brown_calf_v2.geo.json",
			"animations/entity/animal/brown_calf_v2.animation.json",
			"textures/entity/animal/brown_calf_v2.png"
	),
	GOAT(
			"geo/entity/animal/goat_v2.geo.json",
			"animations/entity/animal/goat_v2.animation.json",
			"textures/entity/animal/goat_v2.png",
			"geo/entity/animal/baby_goat_v2.geo.json",
			"animations/entity/animal/baby_goat_v2.animation.json",
			"textures/entity/animal/baby_goat_v2.png"
	),
	SHEEP(
			"geo/entity/animal/sheep_v2.geo.json",
			"animations/entity/animal/sheep_v2.animation.json",
			"textures/entity/animal/sheep_v2.png",
			"geo/entity/animal/baby_sheep_v2.geo.json",
			"animations/entity/animal/baby_sheep_v2.animation.json",
			"textures/entity/animal/baby_sheep_v2.png"
	),
	SHEARED_SHEEP(
			"geo/entity/animal/sheared_sheep_v2.geo.json",
			"animations/entity/animal/sheared_sheep_v2.animation.json",
			"textures/entity/animal/sheared_sheep_v2.png",
			"geo/entity/animal/baby_sheep_v2.geo.json",
			"animations/entity/animal/baby_sheep_v2.animation.json",
			"textures/entity/animal/baby_sheep_v2.png"
	),
	PIG(
			"geo/entity/animal/pig_v2.geo.json",
			"animations/entity/animal/pig_v2.animation.json",
			"textures/entity/animal/pig_v2.png",
			"geo/entity/animal/baby_pig_v2.geo.json",
			"animations/entity/animal/baby_pig_v2.animation.json",
			"textures/entity/animal/baby_pig_v2.png"
    ),
    BLUE_CHICKEN(
            "geo/entity/animal/blue_hen.geo.json",
            "animations/entity/animal/blue_hen.animation.json",
            "textures/entity/animal/blue_hen.png",
            "geo/entity/animal/blue_chick.geo.json",
            "animations/entity/animal/blue_chick.animation.json",
            "textures/entity/animal/blue_chick.png"
    ),
	BROWN_CHICKEN(
			"geo/entity/animal/brown_hen.geo.json",
			"animations/entity/animal/brown_hen.animation.json",
			"textures/entity/animal/brown_hen.png",
			"geo/entity/animal/brown_chick.geo.json",
			"animations/entity/animal/brown_chick.animation.json",
			"textures/entity/animal/brown_chick.png"
	);

	private final String adultModel;
	private final String adultAnimation;
	private final String adultTexture;
	private final String babyModel;
	private final String babyAnimation;
	private final String babyTexture;

	CoopAnimalVariant(String adultModel,
	                  String adultAnimation,
	                  String adultTexture,
	                  String babyModel,
	                  String babyAnimation,
	                  String babyTexture) {
		this.adultModel = adultModel;
		this.adultAnimation = adultAnimation;
		this.adultTexture = adultTexture;
		this.babyModel = babyModel;
		this.babyAnimation = babyAnimation;
		this.babyTexture = babyTexture;
	}

	public String modelPath(boolean baby) {
		return baby ? babyModel : adultModel;
	}

	public String animationPath(boolean baby) {
		return baby ? babyAnimation : adultAnimation;
	}

	public String texturePath(boolean baby) {
		return baby ? babyTexture : adultTexture;
	}
}