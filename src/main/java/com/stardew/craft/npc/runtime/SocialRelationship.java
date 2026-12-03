package com.stardew.craft.npc.runtime;

/** The relationship caption for one character as seen by one farmer. */
public enum SocialRelationship {
    SINGLE("game_menu.social.single_male", "game_menu.social.single_female"),
    DATING("game_menu.social.boyfriend", "game_menu.social.girlfriend"),
    ENGAGED("marriage.engaged", "marriage.engaged"),
    MARRIED("marriage.husband", "marriage.wife"),
    DIVORCED("family.ex_husband", "family.ex_wife"),
    MARRIED_TO_OTHER("game_menu.social.married_male", "game_menu.social.married_female"),
    HOUSEMATE("game_menu.social.housemate_male", "game_menu.social.housemate_female");

    private final String maleKey;
    private final String femaleKey;

    SocialRelationship(String maleKey, String femaleKey) {
        this.maleKey = "stardewcraft." + maleKey;
        this.femaleKey = "stardewcraft." + femaleKey;
    }

    public String label(boolean male) {
        return male ? maleKey : femaleKey;
    }

}
