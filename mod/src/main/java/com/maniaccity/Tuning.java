package com.maniaccity;

/** All balance numbers in one place. Tweak freely. Time is in ticks (20 = 1 s, 24000 = 1 in-game day). */
public final class Tuning {
    private Tuning() {}

    /** Replace every villager with a Citizen (profession mapped from the villager job). */
    public static final boolean CONVERT_VILLAGERS = true;
    /** Chance that a freshly converted police officer gets a police dog. */
    public static final float POLICE_DOG_CHANCE = 0.4f;

    // --- Suspicion / wanted level ---
    /** Suspicion needed for 1..5 stars. */
    public static final float[] STAR_THRESHOLDS = {20f, 65f, 125f, 205f, 300f};
    /** Suspicion that fades per minute: in town, and out in the wild (no city within FAR_FROM_CITY blocks): the police lose you. */
    public static final float SUSPICION_DECAY_PER_MINUTE = 6.0f, SUSPICION_DECAY_FAR_PER_MINUTE = 18.0f;
    public static final double FAR_FROM_CITY = 260.0D;
    /** Police start chasing at this many stars. */
    public static final int STARS_TO_CHASE = 1;

    // --- Citizens ---
    public static final float DEFAULT_TRUST = 10f;
    public static final float TRUST_TO_LURE = 50f;
    public static final long LURE_TICKS = 6000L;
    public static final int WITNESS_RADIUS = 20;
    public static final int DISCOVERY_RADIUS = 14;
    public static final int REPORT_DELAY_MIN = 100;
    public static final int REPORT_DELAY_MAX = 500;
    /** A friend not seen for this long (while the area is loaded) is reported missing. */
    public static final long MISSING_AFTER_TICKS = 24000L;

    // --- Evidence ---
    /** Smell below this is ignored by dogs. Smell value is also the detection radius in blocks. */
    public static final float DOG_MIN_SMELL = 6f;
    public static final float CITIZEN_ARREST_SUSPICION = 60f;
    public static final long BLOODY_TICKS = 6000L;

    // --- Economy ---
    public static final int ORGAN_PRICE = 12;

    // --- Jail ---
    public static final int JAIL_TICKS = 3600;

    // --- Dispatch ---
    public static final int CALL_EXPIRE_TICKS = 12000;
    public static final int POLICE_UNITS = 2;
    public static final double RESPONDER_SEARCH = 128.0D;

    // --- Court and prison ---
    /** Ticks until a pending trial starts by itself (the defendant can start it sooner with /trial start). */
    public static final int TRIAL_AUTO_TICKS = 2400;
    public static final int LAWYER_PRIVATE_COST = 12;
    public static final int BRIBE_COST = 20;
    public static final int MIN_SENTENCE = 2400;
    public static final int MAX_SENTENCE = 24000;
    /** Chance that a generated city hides a killer among its residents. */
    public static final float MANIAC_CITY_CHANCE = 0.35f;
    public static final float LOCKPICK_SUCCESS = 0.4f;

    // --- Daily schedule (day time ticks, 0 = morning) ---
    public static final long WORK_START = 1000L;
    public static final long WORK_END = 9000L;
    public static final long EVENING = 13000L;
    public static final long CLUB_END = 18000L;
    public static final long SLEEP_START = 14000L;
    public static final long SLEEP_END = 23000L;
    // --- Real estate ---
    public static final int HOUSE_PRICE_MIN = 1200;
    public static final int HOUSE_PRICE_STEP = 200;
    public static final float HOUSE_SELL_RATIO = 0.7f;
    public static final int PROPERTY_DAILY_INCOME = 25;

    // --- Phone, jobs, social ---
    public static final long SHIFT_COOLDOWN_TICKS = 600L;
    /** A shift level is gained every this many completed shifts. */
    public static final int SHIFTS_PER_LEVEL = 4;
    public static final float TRUST_TO_GIVE_NUMBER = 20f;
    public static final float TRUST_TO_BORROW = 60f;
    public static final int BORROW_AMOUNT = 60;
    public static final int LOTTERY_PRICE = 10;
    public static final int TAXI_BASE = 8;
    public static final int TAXI_PER_100_BLOCKS = 6;
    public static final int HOSPITAL_BILL = 40;
    public static final float TANK_LITERS = 50.0F;
    public static final float START_FUEL = 35.0F;
    public static final int FUEL_PRICE = 2;
    // casino
    public static final int CASINO_PRICE = 4000;
    public static final int CASINO_MAX_BET = 1000;
    // underworld and tax
    public static final int KILL_LOOT_MIN = 15, KILL_LOOT_RANGE = 35;
    public static final int LAUNDER_DAILY_CAP = 1500;
    public static final float LAUNDER_CUT = 0.85F;       // the owner keeps 85% of laundered money
    public static final float TAX_RATE = 0.10F;
    public static final long AUDIT_FREE_MARGIN = 300L;   // laundered beyond declared income x2 + this triggers audits
    public static final float AUDIT_CHANCE = 0.6F;
    public static final float AUDIT_FINE = 0.5F;
    public static final float AUDIT_SUSPICION = 3.0F;
    // oil
    public static final int DERRICK_INTERVAL = 2400;
    public static final int DERRICK_CAP = 64;
    public static final int LITERS_PER_BARREL = 10;
    // garage
    public static final int REPAIR_PER_POINT = 2;
    public static final int ENGINE_UPGRADE_BASE = 400, TIRE_UPGRADE_BASE = 250, REPAINT_PRICE = 150, MAX_TUNE = 3;
    /** A used car fetches this share of the price of a new one (before damage and tuning). */
    public static final double RESALE_SHARE = 0.65D;
    public static final float CHOP_SHARE = 0.55F;
    // gang
    public static final float TRUST_TO_HIRE = 80f;
    public static final int HIRE_COST = 300, CREW_WAGE = 40, CREW_MAX = 3;
    /** Killing a famous citizen: suspicion multiplier on witness reports and immediate evidence weight. */
    public static final float FAMOUS_REPORT_MULT = 2.5f;
    public static final float FAMOUS_CORPSE_WEIGHT = 70f;

    // ---- phase 9: ransom, occupation ----
    public static final int RANSOM_WAIT_TICKS = 1800;
    public static final float RANSOM_POLICE_TIP = 0.4f;
    public static final float RANSOM_SUSPICION = 15.0f;
    public static final int OCCUPY_RADIUS = 30;
    public static final int OCCUPY_CREW_MIN = 2;
    public static final int OCCUPY_DAILY_INCOME = 250;
    public static final int OCCUPY_COST = 800;

    // ---- phase 10: army, growth ----
    public static final int ARMY_DAYS = 5, ARMY_PAY = 150, ARMY_BONUS = 500;
    public static final float DESERT_SUSPICION = 20.0f;
    public static final int GROWTH_MAX_PLOTS = 80;
    public static final int GROWTH_PLAYER_NEAR = 128;
    public static final int RULER_SALARY = 200, CAMPAIGN_COST = 500, COUP_SUSPICION = 30, ROAD_MAX_DIST = 1200, ROAD_BLOCK_COST = 3;
    public static final int MAX_BUILDERS = 12, BUILDER_HIRE_COST = 100;
    /** A mayor can build cell masts (modern, quality 2) at this price from the treasury, this many per city. */
    public static final int TOWER_COST = 400, MAX_CIVIC_TOWERS = 4;
    /** Chance that an officer sent to a one-star call takes the baton instead of the pistol. */
    public static final float BATON_CHANCE_ONE_STAR = 0.5F;
    public static final long GROWTH_STAGE_TICKS = 100L, GROWTH_STALL_TICKS = 12000L;

    // ---- phase 14: passports, elections, rule, decay ----
    /** Days between two elections, days from the first sight of a city to its first election, days of registration and of voting. */
    public static final int TERM_DAYS = 10, FIRST_ELECTION_DELAY = 4, REG_DAYS = 3, VOTE_DAYS = 3;
    public static final int PASSPORT_FEE = 100, CANDIDATE_FEE = 1500, CAMPAIGN_FEE = 300, PASSPORT_MIN_DAYS = 2;
    public static final float CANDIDATE_RESPECT = 30.0F, CANDIDATE_POPULARITY = 25.0F;
    public static final int TRAITOR_BAN_DAYS = 15, TRAITOR_SUSPICION = 60, BAN_AFTER_FRAUD_DAYS = 30;
    public static final int POST_SALARY = 25, LIQUIDITY_PACK_COST = 400;
    public static final float TRUST_TO_POST = 45.0F;
    public static final float DONATE_PER_RESPECT = 100.0F, DONATE_RESPECT_CAP_PER_DAY = 10.0F, HELP_RESPECT_CAP_PER_DAY = 4.0F;
}
