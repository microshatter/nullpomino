package mu.nu.nullpo.game.subsystem.mode;

import java.util.Random;
import java.util.ArrayList;
import java.util.List;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.concurrent.CompletionStage;

import mu.nu.nullpo.game.component.BGMStatus;
import mu.nu.nullpo.game.component.Controller;
import mu.nu.nullpo.game.event.EventReceiver;
import mu.nu.nullpo.game.play.GameEngine;
import mu.nu.nullpo.util.CustomProperties;
import mu.nu.nullpo.util.GeneralUtil;
import mu.nu.nullpo.game.component.Block;
import mu.nu.nullpo.game.component.Field;
import mu.nu.nullpo.game.component.Piece;

import org.apache.log4j.Logger;

public class TowerClimbDuo extends AbstractMode {
    static final Logger log = Logger.getLogger(TowerClimbDuo.class);

    private static final int CURRENT_VERSION = 1;
    
    private static final int MAX_PLAYERS = 2;

    // Game Settings
    private static final int EVENT_NONE = 0,
                             EVENT_SINGLE = 1,
                             EVENT_DOUBLE = 2,
                             EVENT_TRIPLE = 3,
                             EVENT_FOUR = 4,
                             EVENT_TSPIN_SINGLE_MINI = 5,
                             EVENT_TSPIN_SINGLE = 6,
                             EVENT_TSPIN_DOUBLE = 7,
                             EVENT_TSPIN_TRIPLE = 8,
                             EVENT_TSPIN_DOUBLE_MINI = 9,
                             EVENT_TSPIN_EZ = 10,
                             EVENT_TSPIN_TRIPLE_MINI = 11,
                             EVENT_TSPIN_ZERO_MINI = 12,
							 EVENT_TSPIN_ZERO = 13;

    private final int[] COMBO_ATTACK_TABLE = {0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 4, 5};

    private final int PLAYER_COLOR_BLOCK = Block.BLOCK_COLOR_GRAY; // Garbage Block

    private static final float[] tableFloors = {0, 50, 150, 300, 450, 650, 850, 1100, 1350, 1650, Float.POSITIVE_INFINITY};
    private static final float[] GravityBumps = {0, 0.48f, 0.3f, 0.3f, 0.3f, 0.3f, 0.3f, 0.3f, 0.3f, 0.3f, 0.3f};
    private static final int[] GravLockDelay = {0, 30, 29, 28, 27, 26, 24, 22, 20, 18, 16};
    private static final int[] GravRevLockDelay = {0, 24, 22, 20, 18, 16, 15, 14, 13, 12, 11};
    private static final int[] SpeedrunReq = {7, 8, 8, 9, 9, 10, 0, 0, 0, 0, 0};

    // Revive task constants
    private static final int REVIVE_MAX_TASKS = 3;
    private static final int RANK_F = 0, RANK_E = 1, RANK_D = 2, RANK_C = 3, RANK_B = 4, RANK_A = 5;
    private static final int[][] REVIVE_GROUP_PATTERNS = {
            {RANK_F},
            {RANK_F, RANK_F},
            {RANK_F, RANK_F, RANK_F},
            {RANK_F, RANK_F, RANK_E},
            {RANK_F, RANK_E, RANK_E},
            {RANK_E, RANK_E, RANK_E},
            {RANK_E, RANK_E, RANK_D},
            {RANK_E, RANK_D, RANK_D},
            {RANK_D, RANK_D, RANK_D},
            {RANK_D, RANK_D, RANK_C},
            {RANK_D, RANK_C, RANK_C},
            {RANK_C, RANK_C, RANK_C},
            {RANK_C, RANK_C, RANK_B},
            {RANK_C, RANK_B, RANK_B},
            {RANK_B, RANK_B, RANK_B},
            {RANK_B, RANK_B, RANK_A},
            {RANK_A, RANK_B, RANK_A}
    };

    private static final int
            T_COMBO = 1,
            T_DOUBLE = 2,
            T_QUAD = 3,
            T_LINES = 4,
            T_OSINGLE = 5,
            T_ODOUBLE = 6,
            T_SZDOUBLE = 7,
            T_LJTRIPLE = 8,
            T_IHOLDLINES = 9,
            T_HOLD = 10,
            T_ROTATE = 11,
            T_SINGLE_CONSEC = 12,
            T_SPIN_CLEAR = 13,
            T_TSPIN_SINGLE = 14,
            T_TSPIN_DOUBLE = 15,
            T_SZSPIN_CLEAR = 16,
            T_LJSPIN_CLEAR = 17,
            T_IFLAT = 18,
            T_PIECES = 19,
            T_ATTACK = 20,
            T_O_CONSEC = 21,
            T_SINGLE_NOCOMBO = 22,
            T_SPAM = 23,
            T_NOCLEAR = 24,
            T_ISPIN_CLEAR = 25,
            T_QUAD_COMBO = 26,
            T_SZ_SINGLE_CONSEC = 27,
            T_NOHOLD_COMBO = 28,
            T_NOCLEARSPIN = 29,
            T_SZLJ_SPIN = 30,
            T_TSPIN_TRIPLE = 31,
            T_NOHOLD = 32,
            T_TRIPLE = 33,
            T_B2B = 34,
            T_HOLD_CONSEC = 35,
            T_SOFTDROP = 36,
            T_TOP3ROWS = 37,
            T_LINES_NOTI = 38,
            T_SZSPIN_TRIPLE = 39,
            T_ODOUBLE_CONSEC = 40,
            T_TSPIN_MINICLEAR = 41,
            T_DOUBLES_SAME_PIECE = 42,
            T_LJ_GARBAGE = 43,
            T_SZ_GARBAGE = 44,
            T_COLUMN_O = 45,
            T_SPIN_CLEAR_COMBO = 46,
            T_ICLEARSPAM = 47,
            T_OCLEAR = 48,
            T_SPIN_BUCKETS = 49,
            T_LJSPIN_TRIPLE = 50,
            T_QUAD_CONSEC = 51,
            T_SINGLES_ONLY = 52,
            T_NOGARBAGE = 53,
            T_NOCANCEL = 54,
            T_TSPIN_DOUBLE_UP = 55,
            T_O_CLEARSPAM = 56,
            T_T_NOROTATE = 57,
            T_TSPIN_COMBO = 58,
            T_ISPIN_DOUBLE = 59,
            T_SZSPIN_CONSEC = 60,
            T_LJSPIN_CONSEC = 61,
            T_COMBO_SPIN = 62,
            T_TSPIN_DTCOLUMN = 63;

    private static final class TaskDef {
        final int type;
        final int target;
        final String text;
        TaskDef(int type, int target, String text) {
            this.type = type;
            this.target = target;
            this.text = text;
        }
    }

    private static final class ReviveTask {
        final TaskDef def;
        int progress;
        int data0;
        int data1;
        int data2;
        int data3;
        ReviveTask(TaskDef def) {
            this.def = def;
        }
    }

    private static final TaskDef[] TASKS_F = {
            new TaskDef(T_COMBO, 3, "3-COMBO"),
            new TaskDef(T_DOUBLE, 2, "2 DOUBLES"),
            new TaskDef(T_QUAD, 1, "QUAD"),
            new TaskDef(T_LINES, 6, "6 LINES"),
            new TaskDef(T_OSINGLE, 1, "O SINGLE"),
            new TaskDef(T_ODOUBLE, 1, "O DOUBLE"),
            new TaskDef(T_SZDOUBLE, 1, "S/Z DOUBLE"),
            new TaskDef(T_LJTRIPLE, 1, "L/J TRIPLE"),
            new TaskDef(T_IHOLDLINES, 3, "3 LINES HOLDING I"),
            new TaskDef(T_HOLD, 8, "8 HOLDS"),
            new TaskDef(T_ROTATE, 20, "20 ROTATIONS"),
            new TaskDef(T_SINGLE_CONSEC, 2, "2 SINGLES IN ROW")
    };

    private static final TaskDef[] TASKS_E = {
            new TaskDef(T_SPIN_CLEAR, 1, "ANY SPIN"),
            new TaskDef(T_TSPIN_SINGLE, 1, "T-SPIN SINGLE"),
            new TaskDef(T_TSPIN_DOUBLE, 1, "T-SPIN DOUBLE"),
            new TaskDef(T_SZSPIN_CLEAR, 1, "S/Z-SPIN CLEAR"),
            new TaskDef(T_LJSPIN_CLEAR, 1, "L/J-SPIN CLEAR"),
            new TaskDef(T_COMBO, 5, "5-COMBO"),
            new TaskDef(T_IFLAT, 2, "2 HORIZ I SINGLES"),
            new TaskDef(T_PIECES, 20, "PLACE 20 PIECES"),
            new TaskDef(T_ATTACK, 6, "SEND 6 ATTACK"),
            new TaskDef(T_O_CONSEC, 2, "2 O PIECES IN ROW"),
            new TaskDef(T_SINGLE_NOCOMBO, 6, "6 SINGLES NO COMBO")
    };

    private static final TaskDef[] TASKS_D = {
            new TaskDef(T_DOUBLE, 4, "4 DOUBLES"),
            new TaskDef(T_SPAM, 3, "3 PIECES NO MOVE/ROTATE"),
            new TaskDef(T_NOCLEAR, 14, "14 PIECES NO CLEAR"),
            new TaskDef(T_SZDOUBLE, 2, "2 S/Z DOUBLES"),
            new TaskDef(T_LJTRIPLE, 2, "2 L/J TRIPLES"),
            new TaskDef(T_ISPIN_CLEAR, 1, "I-SPIN CLEAR"),
            new TaskDef(T_ROTATE, 80, "80 ROTATIONS"),
            new TaskDef(T_QUAD_COMBO, 1, "QUAD ON COMBO"),
            new TaskDef(T_SZ_SINGLE_CONSEC, 2, "2 S/Z SINGLES IN ROW"),
            new TaskDef(T_NOHOLD_COMBO, 3, "3-COMBO NO HOLD"),
            new TaskDef(T_NOCLEARSPIN, 3, "3 ZERO-LINE SPINS"),
            new TaskDef(T_SZLJ_SPIN, 2, "2 S/Z/L/J SPINS")
    };

    private static final TaskDef[] TASKS_C = {
            new TaskDef(T_TSPIN_TRIPLE, 1, "T-SPIN TRIPLE"),
            new TaskDef(T_NOHOLD, 25, "25 PIECES NO HOLD"),
            new TaskDef(T_TRIPLE, 3, "3 TRIPLES"),
            new TaskDef(T_B2B, 4, "B2B x4"),
            new TaskDef(T_HOLD_CONSEC, 12, "HOLD 12 PIECES IN ROW"),
            new TaskDef(T_SOFTDROP, 10, "10 PIECES SOFTDROP"),
            new TaskDef(T_TOP3ROWS, 3, "TOP 3 ROWS 3 SEC"),
            new TaskDef(T_LINES_NOTI, 10, "10 LINES NO T/I"),
            new TaskDef(T_SZSPIN_TRIPLE, 1, "S/Z-SPIN TRIPLE"),
            new TaskDef(T_ODOUBLE_CONSEC, 2, "2 O DOUBLES IN ROW"),
            new TaskDef(T_TSPIN_MINICLEAR, 4, "4 T-SPIN MINIS"),
            new TaskDef(T_ATTACK, 14, "SEND 14 ATTACK"),
            new TaskDef(T_DOUBLES_SAME_PIECE, 3, "3 DOUBLES SAME PIECE"),
            new TaskDef(T_LJ_GARBAGE, 1, "L/J SPIN GARBAGE"),
            new TaskDef(T_SZ_GARBAGE, 1, "S/Z SPIN GARBAGE"),
            new TaskDef(T_COLUMN_O, 3, "3 O IN COLUMN 1"),
            new TaskDef(T_SPIN_CLEAR_COMBO, 2, "2 SPINS IN COMBO"),
            new TaskDef(T_ICLEARSPAM, 1, "I SINGLE NO MOVE/ROTATE")
    };

    private static final TaskDef[] TASKS_B = {
            new TaskDef(T_OCLEAR, 6, "6 LINES WITH O"),
            new TaskDef(T_SPIN_BUCKETS, 3, "3 SPIN PIECES"),
            new TaskDef(T_QUAD, 4, "4 QUADS"),
            new TaskDef(T_SPAM, 5, "5 PIECES NO MOVE/ROTATE"),
            new TaskDef(T_LJSPIN_TRIPLE, 1, "L/J-SPIN TRIPLE"),
            new TaskDef(T_QUAD_CONSEC, 2, "2 QUADS IN ROW"),
            new TaskDef(T_SINGLES_ONLY, 8, "8 SINGLES NO HOLD"),
            new TaskDef(T_NOGARBAGE, 4, "NO GARBAGE 4 SEC"),
            new TaskDef(T_ROTATE, 300, "300 ROTATIONS"),
            new TaskDef(T_NOCANCEL, 8, "NO CANCEL 8 SEC"),
            new TaskDef(T_TSPIN_DOUBLE_UP, 1, "T-SPIN DOUBLE UP"),
            new TaskDef(T_O_CLEARSPAM, 1, "O DOUBLE NO MOVE/ROTATE"),
            new TaskDef(T_T_NOROTATE, 3, "3 T PIECES NO ROTATE"),
            new TaskDef(T_TSPIN_COMBO, 1, "T-SPIN DOUBLE COMBO")
    };

    private static final TaskDef[] TASKS_A = {
            new TaskDef(T_COMBO, 7, "7-COMBO"),
            new TaskDef(T_ISPIN_DOUBLE, 1, "I-SPIN DOUBLE"),
            new TaskDef(T_SZSPIN_CONSEC, 2, "2 S/Z SPIN DOUBLES"),
            new TaskDef(T_LJSPIN_CONSEC, 2, "2 L/J SPIN DOUBLES"),
            new TaskDef(T_LINES, 40, "40 LINES"),
            new TaskDef(T_COMBO_SPIN, 4, "4 SPINS IN COMBO"),
            new TaskDef(T_TSPIN_DTCOLUMN, 1, "T-SPIN EDGE COLUMN")
    };

    private static final TaskDef[][] TASK_POOLS = {
            TASKS_F, TASKS_E, TASKS_D, TASKS_C, TASKS_B, TASKS_A
    };

    // Game Stats
    private int kos;

    private int bgmlv;

    private int[] garbage;
    private int garbageSent;
    private List<Integer>[] garbageEntries;
    private int[] lastHole;
    private int[] garbage_inteval;
    private int[] garbage_rising_amount;
    private float[] per_line_change;
    private float[] per_group_change;
    private float[] backfirePending;

    private int[] lastEvent;
    private int[] lastCombo;
    private int[] lastPiece;

    private int[] b2b;

    // CLimbing
    private int current_floor;
    private float altitude;
    private float altitude_bonus;
    private int speed_rank;
    private float speed_exp;
    private int speed_rank_locked_until;
    private boolean last_rank_change_was_promote;
    private int promotion_fatigue;
    private boolean hyperspeed;

    // Mods (per player, except DUO which is shared)
    // 0 = disabled, 1 = enabled, 2 = reverse
    private int[] mod_ex = new int[MAX_PLAYERS]; // Expert
    private int[] mod_nh = new int[MAX_PLAYERS]; // No Hold
    private int[] mod_ms = new int[MAX_PLAYERS]; // Messiness
    private int[] mod_gv = new int[MAX_PLAYERS]; // Gravity
    private int[] mod_vl = new int[MAX_PLAYERS]; // Volatility
    private int[] mod_dh = new int[MAX_PLAYERS]; // Double Hole
    private int[] mod_in = new int[MAX_PLAYERS]; // Invisible
    private int[] mod_as = new int[MAX_PLAYERS]; // All Spin
    private int mod_dp = 1; // Duo (1 = normal, 2 = reverse)

    private int[] as_previous_action;
    private int[] as_previous_action_piece;
    private boolean[] as_last_spin_zero;

    // Fatigue
    private int fatigue_permanent_lines;
    private int[] current_permanent_lines;
    private float fatigue_damage_multipier;
    private int[] next_permanent_line_delay;

    // Duo related
    private int revives;
    private int gameTime;
    private int reviveTargetPlayer;
    private int reviveTaskCount;
    private int reviveActiveTask;
    private ReviveTask[] reviveTasks = new ReviveTask[REVIVE_MAX_TASKS];
    private boolean[] alive = new boolean[MAX_PLAYERS];
    private boolean[] dead = new boolean[MAX_PLAYERS];
    private boolean[] waitingRevive = new boolean[MAX_PLAYERS];
    private boolean r2pReviveDifficultyApplied;
    private int[] lastHoldTotal;
    private int[] lastRotateTotal;
    private int[] lastLockHoldTotal;

    private int version;

    private boolean[] option_guideline = new boolean[MAX_PLAYERS];

    private boolean game_started;

    /*
	 * Number of players
	 */
	    @Override
	    public int getPlayers() {
	        return MAX_PLAYERS;
	    }

	    @Override
	    public boolean isVSMode() {
	        return true;
	    }

    // Game Engine Helper Functions
    private int return_frames_by_seconds(int seconds) {
        return seconds * 60;
    }
    
    private int return_frames_by_minutes(Float minutes) {
        return (int) (minutes * 3600);
    }

    @Override
    public String getName() {
        return "TOWER CLIMB DUO";
    }

    @Override
    @SuppressWarnings("unchecked")
    public void playerInit(GameEngine engine, int playerID) {
        // Base Engine loader
        owner = engine.owner;
        receiver = engine.owner.receiver;
        engine.gameoverAll = false;

        if (garbage == null) {
            garbage = new int[MAX_PLAYERS];
            garbageEntries = new List[MAX_PLAYERS];
            lastHole = new int[MAX_PLAYERS];
            garbage_inteval = new int[MAX_PLAYERS];
            garbage_rising_amount = new int[MAX_PLAYERS];
            per_line_change = new float[MAX_PLAYERS];
            per_group_change = new float[MAX_PLAYERS];
            backfirePending = new float[MAX_PLAYERS];
            lastEvent = new int[MAX_PLAYERS];
            lastCombo = new int[MAX_PLAYERS];
            lastPiece = new int[MAX_PLAYERS];
            b2b = new int[MAX_PLAYERS];
            as_previous_action = new int[MAX_PLAYERS];
            as_previous_action_piece = new int[MAX_PLAYERS];
            as_last_spin_zero = new boolean[MAX_PLAYERS];
            current_permanent_lines = new int[MAX_PLAYERS];
            next_permanent_line_delay = new int[MAX_PLAYERS];
            lastHoldTotal = new int[MAX_PLAYERS];
            lastRotateTotal = new int[MAX_PLAYERS];
            lastLockHoldTotal = new int[MAX_PLAYERS];
        }

        if (playerID == 0) {
            garbageSent = 0;
            altitude = 0.0f;
            altitude_bonus = 0.0f;
            speed_rank = 1;
            speed_exp = 0;
            kos = 0;
            last_rank_change_was_promote = false;
            promotion_fatigue = 0;
            speed_rank_locked_until = 0;
            current_floor = 1;
            game_started = false;
            hyperspeed = false;
            gameTime = 0;
            revives = 0;
            reviveTargetPlayer = -1;
            reviveTaskCount = 0;
            reviveActiveTask = 0;
            reviveTasks = new ReviveTask[REVIVE_MAX_TASKS];
            r2pReviveDifficultyApplied = false;
            fatigue_permanent_lines = 0;
            fatigue_damage_multipier = 1.0f;

            for (int i = 0; i < MAX_PLAYERS; i++) {
                garbage[i] = 0;
                garbageEntries[i] = new ArrayList<Integer>();
                lastHole[i] = -1;
                garbage_inteval[i] = 6;
                garbage_rising_amount[i] = 0;
                per_line_change[i] = 0;
                per_group_change[i] = 0;
                backfirePending[i] = 0;
                lastEvent[i] = EVENT_NONE;
                lastCombo[i] = 0;
                lastPiece[i] = 0;
                b2b[i] = 0;
                as_previous_action[i] = EVENT_NONE;
                as_previous_action_piece[i] = 0;
                as_last_spin_zero[i] = false;
                current_permanent_lines[i] = 0;
                next_permanent_line_delay[i] = 0;
                lastHoldTotal[i] = 0;
                lastRotateTotal[i] = 0;
                lastLockHoldTotal[i] = 0;
                alive[i] = false;
                dead[i] = false;
                waitingRevive[i] = false;
            }
        }

        if (owner.replayMode) {
            loadSetting(owner.replayProp);
            loadPlayerSetting(engine, owner.replayProp);
        } else {
            version = CURRENT_VERSION;
            loadPlayerSetting(engine, owner.modeConfig);
        }
    }

    protected void loadSetting(CustomProperties prop) {}

    protected void saveSetting(CustomProperties prop) {}

    private void loadPlayerSetting(GameEngine engine, CustomProperties prop) {
        int playerID = engine.playerID;
        option_guideline[playerID] = prop.getProperty("towerclimbduo.guideline.p" + playerID, false);
        mod_ex[playerID] = prop.getProperty("towerclimbduo.expert.p" + playerID, 0);
        mod_nh[playerID] = prop.getProperty("towerclimbduo.nohold.p" + playerID, 0);
        mod_ms[playerID] = prop.getProperty("towerclimbduo.messiness.p" + playerID, 0);
        mod_gv[playerID] = prop.getProperty("towerclimbduo.gravity.p" + playerID, 0);
        mod_vl[playerID] = prop.getProperty("towerclimbduo.volatility.p" + playerID, 0);
        mod_dh[playerID] = prop.getProperty("towerclimbduo.doublehole.p" + playerID, 0);
        mod_in[playerID] = prop.getProperty("towerclimbduo.invisible.p" + playerID, 0);
        mod_as[playerID] = prop.getProperty("towerclimbduo.allspin.p" + playerID, 0);
        mod_dp = prop.getProperty("towerclimbduo.duo", 1);
    }

    private void savePlayerSetting(GameEngine engine, CustomProperties prop) {
        int playerID = engine.playerID;
        prop.setProperty("towerclimbduo.guideline.p" + playerID, option_guideline[playerID]);
        prop.setProperty("towerclimbduo.expert.p" + playerID, mod_ex[playerID]);
        prop.setProperty("towerclimbduo.nohold.p" + playerID, mod_nh[playerID]);
        prop.setProperty("towerclimbduo.messiness.p" + playerID, mod_ms[playerID]);
        prop.setProperty("towerclimbduo.gravity.p" + playerID, mod_gv[playerID]);
        prop.setProperty("towerclimbduo.volatility.p" + playerID, mod_vl[playerID]);
        prop.setProperty("towerclimbduo.doublehole.p" + playerID, mod_dh[playerID]);
        prop.setProperty("towerclimbduo.invisible.p" + playerID, mod_in[playerID]);
        prop.setProperty("towerclimbduo.allspin.p" + playerID, mod_as[playerID]);
        prop.setProperty("towerclimbduo.duo", mod_dp);
    }
    
    private void sendAttack(GameEngine engine, int amount) {
        if (amount <= 0) return;
        float alt_add = 0.25f * speed_rank * amount;

        altitude_bonus += alt_add;
        speed_exp += amount + 0.05;
        addReviveTaskAttack(engine.playerID, amount);
    }
        
    private void recieveAttack(GameEngine engine, int amount) {
        if (amount <= 0) return;
        int playerID = engine.playerID;
        garbageEntries[playerID].add(amount);
        garbage[playerID] += amount;
        if (garbage[playerID] >= 4) {
            engine.playSE("danger");
        }
    }
        
    private void recieveInstantAttack(GameEngine engine, int amount) {
        if (amount <= 0) return;
        int playerID = engine.playerID;
        garbageEntries[playerID].add(amount);
        garbage[playerID] += amount;
        if (garbage[playerID] >= 4) {
            engine.playSE("danger");
        }
    }

    private void applyBackfire(GameEngine engine, int playerID, int amount) {
        if (mod_dp != 2 || amount <= 0) return;
        backfirePending[playerID] += amount * 0.5f;
        int lines = (int) backfirePending[playerID];
        if (lines <= 0) return;
        backfirePending[playerID] -= lines;

        int other = 1 - playerID;
        int targetID = (other >= 0 && other < MAX_PLAYERS && alive[other]) ? other : playerID;
        GameEngine target = owner.engine[targetID];
        if (target == null || target.field == null) return;
        int width = target.field.getWidth();
        for (int i = 0; i < lines; i++) {
            target.field.addSingleHoleGarbage(target.random.nextInt(width), PLAYER_COLOR_BLOCK, target.getSkin(), 1);
        }
        // Keep the partner's active piece aligned with the pushed-up field
        target.syncActivePieceWithFieldPushUp();
        target.playSE("garbage");
    }

    private int garbagecancel(GameEngine engine, int amount) {
        int playerID = engine.playerID;
        int remaining_lines = amount;
        int cancelled = 0;
        while (getTotalAmount(playerID) > 0 && remaining_lines > 0) {
            cancelled++;
            remaining_lines--;
            int groupGarbageRemain = garbageEntries[playerID].get(0) - 1;
            garbageEntries[playerID].set(0, groupGarbageRemain);
            if (groupGarbageRemain <= 0) {
                garbageEntries[playerID].remove(0);
                lastHole[playerID] = engine.random.nextInt(engine.field.getWidth());
            }
        }
        garbage[playerID] = getTotalAmount(playerID);
        return cancelled;
    }

    private void garbagerising(GameEngine engine, int lines) {
        int playerID = engine.playerID;
        int remaining_lines = lines;
        while (getTotalAmount(playerID) > 0 && remaining_lines > 0) {
            engine.field.addSingleHoleGarbage(lastHole[playerID], PLAYER_COLOR_BLOCK, engine.getSkin(), 1);
            remaining_lines -= 1;
            int groupGarbageRemain = garbageEntries[playerID].get(0) - 1;
            garbageEntries[playerID].set(0, groupGarbageRemain);
            if (groupGarbageRemain <= 0) {
                garbageEntries[playerID].remove(0);
                lastHole[playerID] = engine.random.nextInt(engine.field.getWidth());
            }
        }
        garbage[playerID] = getTotalAmount(playerID);
        engine.playSE("garbage");
    }

    private void garbagerisingQP(GameEngine engine, int lines) {
        int playerID = engine.playerID;
        int remaining_lines = lines;
        while (getTotalAmount(playerID) > 0 && remaining_lines > 0) {
            engine.field.addSingleHoleGarbage(lastHole[playerID], PLAYER_COLOR_BLOCK, engine.getSkin(), 1);
            remaining_lines -= 1;
            int groupGarbageRemain = garbageEntries[playerID].get(0) - 1;
            garbageEntries[playerID].set(0, groupGarbageRemain);
            if (engine.random.nextFloat(1.0f) <= per_line_change[playerID]) {
                lastHole[playerID] = engine.random.nextInt(engine.field.getWidth());
            }
            if (groupGarbageRemain <= 0) {
                garbageEntries[playerID].remove(0);
                if (engine.random.nextFloat(1.0f) <= per_group_change[playerID]) {
                    lastHole[playerID] = engine.random.nextInt(engine.field.getWidth());
                }
            }
        }
        garbage[playerID] = getTotalAmount(playerID);
        engine.playSE("garbage");
    }

    private int getTotalAmount(int playerID) {
        int amount = 0;
        for (int i = 0; i < garbageEntries[playerID].size(); i++) {
            amount += garbageEntries[playerID].get(i);
        }
        return amount;
    }

    private void setGarbageMesiness(int playerID) {
        int time = gameTime;
        float x = 0.0f;
        float y = 0.0f;
        if (mod_ex[playerID] > 0) {
            x = current_floor * 0.05f;
        } else {
            x = current_floor * 0.03f;
        }
        if (mod_ms[playerID] > 0) {
            if (mod_ms[playerID] == 1) {
                x += 0.25f;
            } else if (mod_ms[playerID] == 2) {
                x += 1;
            }
        }
        if (mod_as[playerID] == 2) {
            x += 0.3f;
        }
        if (mod_ex[playerID] == 2 && time >= return_frames_by_minutes(11.0f)) {
            x = 1.0f;
            y = 1.0f;
        }
        per_line_change[playerID] = x;
        per_group_change[playerID] = y;
    }

    private void setTimeFatigue() {
        int time = gameTime;
        int perm_lines = 0;
        float damage_multipier = 1.0f;
        
        // reverse EX
        if (mod_ex[0] == 2) {
            if (time >= return_frames_by_minutes(6.0f)) {
                // garbage messier
            } 
            if (time >= return_frames_by_minutes(7.0f)) {
                damage_multipier += 0.25;
            } 
            if (time >= return_frames_by_minutes(8.0f)) {
                perm_lines += 3;
            } 
            if (time >= return_frames_by_minutes(9.0f)) {
                damage_multipier += 0.25;
            } 
            if (time >= return_frames_by_minutes(10.0f)) {
                perm_lines += 5;
            } 
            if (time >= return_frames_by_minutes(11.0f)) {
                // garbage much messier
            } 
            if (time >= return_frames_by_minutes(12.0f)) {
                perm_lines += 12;
            }
        } else if (mod_dp == 2) {
            if (time >= return_frames_by_minutes(1.0f)) {
                // garbage messier 5%
            } 
            if (time >= return_frames_by_minutes(1.5f)) {
                // garbage messier 15%
            } 
            if (time >= return_frames_by_minutes(2.0f)) {
                // garbage messier 30%
            } 
            if (time >= return_frames_by_minutes(2.5f)) {
                // garbage messier 20%
            } 
            if (time >= return_frames_by_minutes(3.0f)) {
                // garbage messier 0%
            } 
            if (time >= return_frames_by_minutes(3.5f)) {
                // garbage messier 10%
            } 
            if (time >= return_frames_by_minutes(4.0f)) {
                // garbage messier 25%
            } 
            if (time >= return_frames_by_minutes(4.5f)) {
                // revive-diff + 3
            } 
            if (time >= return_frames_by_minutes(5.0f)) {
                // garbage messier 10%
            } 
            if (time >= return_frames_by_minutes(5.5f)) {
                perm_lines += 4;
            } 
            if (time >= return_frames_by_minutes(6.0f)) {
                // garbage messier 30%
            } 
            if (time >= return_frames_by_minutes(6.5f)) {
                // garbage messier 40%
            } 
            if (time >= return_frames_by_minutes(7.0f)) {
                // garbage messier 50%
            } 
            if (time >= return_frames_by_minutes(7.5f)) {
                // garbage messier 60%
            } 
            if (time >= return_frames_by_minutes(8.0f)) {
                damage_multipier += 0.25;
            } 
            if (time >= return_frames_by_minutes(8.5f)) {
                // REVIVE DISABLED with impossible X difficulty
            } 
            if (time >= return_frames_by_minutes(9.5f)) {
                // garbage messier 20%
            } 
            if (time >= return_frames_by_minutes(10.0f)) {
                // garbage messier 10%
            } 
            if (time >= return_frames_by_minutes(10.5f)) {
                perm_lines += 12;
            } 
        } else {
            if (time >= return_frames_by_minutes(8.0f)) {
                perm_lines += 2;
            } 
            if (time >= return_frames_by_minutes(9.0f)) {
                damage_multipier += 0.25;
            } 
            if (time >= return_frames_by_minutes(10.0f)) {
                perm_lines += 3;
            } 
            if (time >= return_frames_by_minutes(11.0f)) {
                damage_multipier += 0.25;
            } 
            if (time >= return_frames_by_minutes(12.0f)) {
                perm_lines += 5;
            } 
        }
        fatigue_permanent_lines = perm_lines;
        fatigue_damage_multipier = damage_multipier;
    }

    private void renderFatigueText(GameEngine engine, int playerID) {
        int time = gameTime;

        // reverse EX
        if (mod_ex[0] == 2) {
            if (time >= return_frames_by_minutes(6.0f) && time <= (return_frames_by_minutes(6.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "YOUR POWER SLIPS...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "GARBAGE RECEIVED BECOMES MESSIER");
            } 
            if (time >= return_frames_by_minutes(7.0f) && time <= (return_frames_by_minutes(7.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "WHISPERS OF DISCONTENT SPREAD...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "RECEIVE 25% MORE GARBAGE");
            } 
            if (time >= return_frames_by_minutes(8.0f) && time <= (return_frames_by_minutes(8.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "PROTESTERS LINE THE STREETS...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "+3 PERMANENT LINES");
            } 
            if (time >= return_frames_by_minutes(9.0f) && time <= (return_frames_by_minutes(9.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "YOUR CLOSEST ALLIES DEFECT...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "RECEIVE 25% MORE GARBAGE");
            } 
            if (time >= return_frames_by_minutes(10.0f) && time <= (return_frames_by_minutes(10.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "PARANOIA CLOUDS YOUR JUDGEMENT...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "+5 PERMANENT LINES");
            } 
            if (time >= return_frames_by_minutes(11.0f) && time <= (return_frames_by_minutes(11.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "THE REVOLUTION HAS BEGUN...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "GARBAGE RECEIVED BECOMES MUCH MESSIER");
            } 
            if (time >= return_frames_by_minutes(12.0f) && time <= (return_frames_by_minutes(12.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "THE END OF AN ERA.");
                receiver.drawMenuFont(engine, playerID, 0, 1, "+12 PERMANENT LINES");
            } 
        } else if (mod_dp == 2) {
            if (time >= return_frames_by_minutes(1.0f) && time <= (return_frames_by_minutes(1.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "THE RELATIONSHIP STAGNATES...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "GARBAGE BECOMES A BIT MESSIER");
            }
            if (time >= return_frames_by_minutes(1.5f) && time <= (return_frames_by_minutes(1.5f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "INSECURITIES GROW STRONGER...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "GARBAGE BECOMES MESSIER");
            }
            if (time >= return_frames_by_minutes(2.0f) && time <= (return_frames_by_minutes(2.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "P2 FEELS NEGLECTED...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "GARBAGE BECOMES MUCH MESSIER");
            }
            if (time >= return_frames_by_minutes(2.5f) && time <= (return_frames_by_minutes(2.5f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "P1 SUCCESSFULLY APOLOGIZES...?");
                receiver.drawMenuFont(engine, playerID, 0, 1, "GARBAGE BECOMES A BIT CLEANER");
            }
            if (time >= return_frames_by_minutes(3.0f) && time <= (return_frames_by_minutes(3.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "THINGS ARE BACK TO HOW THEY SHOULD BE...!");
                receiver.drawMenuFont(engine, playerID, 0, 1, "GARBAGE BECOMES MUCH CLEANER");
            }
            if (time >= return_frames_by_minutes(3.5f) && time <= (return_frames_by_minutes(3.5f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "THE WEIGHT OF WORDS UNSPOKEN...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "GARBAGE BECOMES MESSIER");
            }
            if (time >= return_frames_by_minutes(4.0f) && time <= (return_frames_by_minutes(4.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "\"WHY CAN'T YOU JUST LISTEN TO ME?\"");
                receiver.drawMenuFont(engine, playerID, 0, 1, "GARBAGE BECOMES MUCH MESSIER");
            }
            if (time >= return_frames_by_minutes(4.5f) && time <= (return_frames_by_minutes(4.5f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "\"THIS IS ALL YOUR FAULT.\"");
                receiver.drawMenuFont(engine, playerID, 0, 1, "REVIVE DIFFICULTY INCREASED");
            }
            if (time >= return_frames_by_minutes(5.0f) && time <= (return_frames_by_minutes(5.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "P2 MAKES THE SAME PROMISE AGAIN...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "GARBAGE BECOMES CLEANER");
            }
            if (time >= return_frames_by_minutes(5.5f) && time <= (return_frames_by_minutes(5.5f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "\"THIS TIME WILL BE DIFFERENT.\"");
                receiver.drawMenuFont(engine, playerID, 0, 1, "+4 PERMANENT GARBAGE");
            }
            if (time >= return_frames_by_minutes(6.0f) && time <= (return_frames_by_minutes(6.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "SOME HABITS CAN'T BE BROKEN...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "GARBAGE BECOMES MUCH MESSIER");
            }
            if (time >= return_frames_by_minutes(6.5f) && time <= (return_frames_by_minutes(6.5f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "ALL TRUST HAS WITHERED AWAY...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "GARBAGE BECOMES MESSIER");
            }
            if (time >= return_frames_by_minutes(7.0f) && time <= (return_frames_by_minutes(7.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "P1 SETS AN ULTIMATUM...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "GARBAGE BECOMES MESSIER");
            }
            if (time >= return_frames_by_minutes(7.5f) && time <= (return_frames_by_minutes(7.5f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "P2 CONTEMPLATES THEIR WASTED EFFORT...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "GARBAGE BECOMES MESSIER");
            }
            if (time >= return_frames_by_minutes(8.0f) && time <= (return_frames_by_minutes(8.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "ONE LAST PAINFUL ARGUMENT...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "RECEIVE 25% MORE GARBAGE");
            }
            if (time >= return_frames_by_minutes(8.5f) && time <= (return_frames_by_minutes(8.5f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "GOODBYE.");
                receiver.drawMenuFont(engine, playerID, 0, 1, "YOU CAN NO LONGER REVIVE", EventReceiver.COLOR_RED);
            }
            if (time >= return_frames_by_minutes(9.5f) && time <= (return_frames_by_minutes(9.5f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "\"I MISS YOU\"");
                receiver.drawMenuFont(engine, playerID, 0, 1, "GARBAGE BECOMES MUCH CLEANER");
            }
            if (time >= return_frames_by_minutes(10.0f) && time <= (return_frames_by_minutes(10.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "WHAT IF...?");
                receiver.drawMenuFont(engine, playerID, 0, 1, "GARBAGE BECOMES A BIT CLEANER");
            }
            if (time >= return_frames_by_minutes(10.5f) && time <= (return_frames_by_minutes(10.5f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "+12 PERMANENT LINES");
            }
        } else {
            if (time >= return_frames_by_minutes(8.0f) && time <= (return_frames_by_minutes(8.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "FATIGUE SETS IN...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "+2 PERMANENT LINES");
            }
            if (time >= return_frames_by_minutes(9.0f) && time <= (return_frames_by_minutes(9.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "YOUR BODY GROWS WEAK...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "RECEIVE 25% MORE GARBAGE");
            }
            if (time >= return_frames_by_minutes(10.0f) && time <= (return_frames_by_minutes(10.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "ALL SENSES BLUR TOGETHER...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "+3 PERMANENT LINES");
            }
            if (time >= return_frames_by_minutes(11.0f) && time <= (return_frames_by_minutes(11.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "YOUR CONSCIOUSNESS FADES...");
                receiver.drawMenuFont(engine, playerID, 0, 1, "RECEIVE 25% MORE GARBAGE");
            }
            if (time >= return_frames_by_minutes(12.0f) && time <= (return_frames_by_minutes(12.0f) + return_frames_by_seconds(5))) {
                receiver.drawMenuFont(engine, playerID, 0, 0, "THIS IS THE END.");
                receiver.drawMenuFont(engine, playerID, 0, 1, "+5 PERMANENT LINES");
            }
        }
    }

    private void addPermanentLine(GameEngine engine, int playerID) {
        int time = gameTime;
        if (time >= next_permanent_line_delay[playerID] && current_permanent_lines[playerID] < fatigue_permanent_lines) {
            engine.field.addHurryupFloor(1, engine.getSkin());
            current_permanent_lines[playerID] += 1;
            if (current_permanent_lines[playerID] >= 8) {
                next_permanent_line_delay[playerID] = time + 60;
            } else {
                next_permanent_line_delay[playerID] = time + 30;
            }
            engine.playSE("garbage");
        }
    }

    private boolean canRevive() {
        if (mod_dp == 2 && gameTime >= return_frames_by_minutes(8.5f)) return false;
        return true;
    }

    private boolean isHeightLocked() {
        if (!game_started || mod_dp != 2) return false;
        return dead[0] || dead[1];
    }

    private void clearReviveTasks() {
        reviveTargetPlayer = -1;
        reviveTaskCount = 0;
        reviveActiveTask = 0;
        reviveTasks = new ReviveTask[REVIVE_MAX_TASKS];
    }

    private boolean isTimeTaskType(int type) {
        return type == T_TOP3ROWS || type == T_NOGARBAGE || type == T_NOCANCEL;
    }

    private int taskTargetFrames(ReviveTask task) {
        return isTimeTaskType(task.def.type) ? task.def.target * 60 : task.def.target;
    }

    private void clampTask(ReviveTask task) {
        int target = taskTargetFrames(task);
        if (task.progress < 0) task.progress = 0;
        if (task.progress > target) task.progress = target;
    }

    private void advanceReviveTask() {
        while (reviveActiveTask < reviveTaskCount) {
            ReviveTask task = reviveTasks[reviveActiveTask];
            if (task == null || task.progress >= taskTargetFrames(task)) {
                reviveActiveTask++;
            } else {
                break;
            }
        }
    }

    private ReviveTask getActiveReviveTask() {
        if (reviveTargetPlayer < 0) return null;
        advanceReviveTask();
        if (reviveActiveTask >= reviveTaskCount) return null;
        return reviveTasks[reviveActiveTask];
    }

    private boolean isReviveTaskAvailable(int playerID, TaskDef def) {
        if (mod_nh[playerID] != 0) {
            if (def.type == T_IHOLDLINES || def.type == T_HOLD || def.type == T_O_CONSEC
                    || def.type == T_NOHOLD || def.type == T_HOLD_CONSEC || def.type == T_ODOUBLE_CONSEC) {
                return false;
            }
        }
        if (mod_dp == 2 && def.type == T_NOGARBAGE) return false;
        return true;
    }

    private TaskDef pickReviveTask(int playerID, int rank, Random rand, ReviveTask[] picked, int pickedCount) {
        TaskDef[] pool = (rank >= 0 && rank < TASK_POOLS.length) ? TASK_POOLS[rank] : TASKS_F;
        for (int attempt = 0; attempt < 64; attempt++) {
            TaskDef def = pool[rand.nextInt(pool.length)];
            if (!isReviveTaskAvailable(playerID, def)) continue;
            boolean duplicate = false;
            for (int i = 0; i < pickedCount; i++) {
                if (picked[i] != null && picked[i].def == def) duplicate = true;
            }
            if (!duplicate) return def;
        }
        for (int i = 0; i < pool.length; i++) {
            if (isReviveTaskAvailable(playerID, pool[i])) return pool[i];
        }
        return TASKS_F[rand.nextInt(TASKS_F.length)];
    }

    private void startReviveTasks(int reviverID, int deadPlayerID) {
        Random rand = owner.engine[reviverID].random;
        int score = current_floor + revives;
        int groupIndex = Math.max(1, Math.min(17, score)) - 1;
        int[] ranks = REVIVE_GROUP_PATTERNS[groupIndex];
        ReviveTask[] picked = new ReviveTask[REVIVE_MAX_TASKS];
        int count = 0;
        for (int i = 0; i < ranks.length && count < REVIVE_MAX_TASKS; i++) {
            TaskDef def = pickReviveTask(reviverID, ranks[i], rand, picked, count);
            if (def != null) picked[count++] = new ReviveTask(def);
        }
        if (groupIndex != REVIVE_GROUP_PATTERNS.length - 1) {
            for (int i = count - 1; i > 0; i--) {
                int j = rand.nextInt(i + 1);
                ReviveTask tmp = picked[i];
                picked[i] = picked[j];
                picked[j] = tmp;
            }
        }
        reviveTasks = picked;
        reviveTaskCount = count;
        reviveActiveTask = 0;
        reviveTargetPlayer = deadPlayerID;
        lastHoldTotal[reviverID] = owner.engine[reviverID].statistics.totalHoldUsed;
        lastRotateTotal[reviverID] = owner.engine[reviverID].statistics.totalPieceRotate;
        lastLockHoldTotal[reviverID] = owner.engine[reviverID].statistics.totalHoldUsed;
        owner.engine[reviverID].playSE("levelup");
    }

    private void revivePlayer(int playerID) {
        GameEngine target = owner.engine[playerID];
        int add = current_floor <= 5 ? 1 : (current_floor <= 9 ? 2 : 3);
        revives += add;

        target.field.reset();
        target.nowPieceObject = null;
        target.holdPieceObject = null;
        target.holdDisable = false;
        target.holdUsedCount = 0;
        target.ctrl.reset();
        target.resetStatc();
        target.gameActive = true;
        target.timerActive = true;
        target.isInGame = true;
        target.gameStarted = true;
        target.blockShowOutlineOnly = false;
        target.stat = GameEngine.Status.MOVE;
        setSpeed(target);

        garbage[playerID] = 0;
        garbageEntries[playerID].clear();
        garbage_rising_amount[playerID] = 0;
        garbage_inteval[playerID] = 6;
        lastHole[playerID] = target.random.nextInt(target.field.getWidth());
        current_permanent_lines[playerID] = 0;
        next_permanent_line_delay[playerID] = gameTime + 30;
        lastEvent[playerID] = EVENT_NONE;
        lastCombo[playerID] = 0;
        lastPiece[playerID] = 0;
        b2b[playerID] = 0;
        backfirePending[playerID] = 0;
        as_previous_action[playerID] = EVENT_NONE;
        as_previous_action_piece[playerID] = 0;
        as_last_spin_zero[playerID] = false;
        lastHoldTotal[playerID] = target.statistics.totalHoldUsed;
        lastRotateTotal[playerID] = target.statistics.totalPieceRotate;
        lastLockHoldTotal[playerID] = target.statistics.totalHoldUsed;
        alive[playerID] = true;
        dead[playerID] = false;
        waitingRevive[playerID] = false;
        clearReviveTasks();
        target.playSE("cool");
    }

    private void endDuoRound() {
        game_started = false;
        for (int i = 0; i < MAX_PLAYERS; i++) {
            alive[i] = false;
            dead[i] = true;
            waitingRevive[i] = false;
            if (owner.engine[i] != null) owner.engine[i].gameoverAll = true;
        }
        clearReviveTasks();
    }

    private void checkReviveComplete() {
        if (reviveTargetPlayer < 0) return;
        advanceReviveTask();
        if (reviveActiveTask < reviveTaskCount) return;
        int deadPlayerID = reviveTargetPlayer;
        revivePlayer(deadPlayerID);
    }

    private void addReviveTaskAttack(int playerID, int amount) {
        if (reviveTargetPlayer < 0 || playerID == reviveTargetPlayer || amount <= 0) return;
        ReviveTask task = getActiveReviveTask();
        if (task != null && task.def.type == T_ATTACK) {
            task.progress += amount;
            clampTask(task);
            advanceReviveTask();
        }
        checkReviveComplete();
    }

    private void resetNoCancelTasks(int playerID) {
        if (reviveTargetPlayer < 0 || playerID == reviveTargetPlayer) return;
        ReviveTask task = getActiveReviveTask();
        if (task != null && task.def.type == T_NOCANCEL) task.progress = 0;
    }

    private boolean isGarbageCleared(Field field) {
        if (field == null) return false;
        for (int y = field.getHiddenHeight() * -1; y < field.getHeightWithoutHurryupFloor(); y++) {
            if (field.getLineFlag(y)) {
                for (int x = 0; x < field.getWidth(); x++) {
                    Block blk = field.getBlock(x, y);
                    if (blk != null && blk.getAttribute(Block.BLOCK_ATTRIBUTE_GARBAGE)) return true;
                }
            }
        }
        return false;
    }

    private boolean fieldHasGarbage(Field field) {
        if (field == null) return false;
        return field.getHighestGarbageBlockY() < field.getHeight();
    }

    private boolean isTop3Rows(Field field) {
        if (field == null) return false;
        return field.getHighestBlockY() <= 2;
    }

    private void updateReviveTasksFrame(GameEngine engine, int playerID) {
        if (reviveTargetPlayer < 0 || playerID == reviveTargetPlayer || !alive[playerID]) return;
        int holdDelta = engine.statistics.totalHoldUsed - lastHoldTotal[playerID];
        int rotateDelta = engine.statistics.totalPieceRotate - lastRotateTotal[playerID];
        lastHoldTotal[playerID] = engine.statistics.totalHoldUsed;
        lastRotateTotal[playerID] = engine.statistics.totalPieceRotate;
        boolean softdropHeld = engine.ctrl.isPress(engine.getDown());
        ReviveTask task = getActiveReviveTask();
        if (task != null) {
            switch (task.def.type) {
                case T_HOLD:
                    task.progress += holdDelta;
                    break;
                case T_ROTATE:
                    task.progress += rotateDelta;
                    break;
                case T_TOP3ROWS:
                    if (isTop3Rows(engine.field)) task.progress++; else task.progress = 0;
                    break;
                case T_NOGARBAGE:
                    if (!fieldHasGarbage(engine.field)) task.progress++; else task.progress = 0;
                    break;
                case T_NOCANCEL:
                    task.progress++;
                    break;
                case T_SOFTDROP:
                    if (!softdropHeld) task.progress = 0;
                    break;
                default:
                    break;
            }
            clampTask(task);
            advanceReviveTask();
        }
        checkReviveComplete();
    }

    private void updateReviveTasksOnLock(GameEngine engine, int playerID, int lines) {
        if (reviveTargetPlayer < 0 || playerID == reviveTargetPlayer || !alive[playerID]) return;
        int pieceId = (engine.nowPieceObject != null) ? engine.nowPieceObject.id : Piece.PIECE_NONE;
        int dir = (engine.nowPieceObject != null) ? engine.nowPieceObject.direction : Piece.DIRECTION_UP;
        boolean isO = pieceId == Piece.PIECE_O;
        boolean isSZ = pieceId == Piece.PIECE_S || pieceId == Piece.PIECE_Z;
        boolean isLJ = pieceId == Piece.PIECE_L || pieceId == Piece.PIECE_J;
        boolean isT = pieceId == Piece.PIECE_T;
        boolean isI = pieceId == Piece.PIECE_I;
        boolean spin = engine.tspin && !engine.tspinez;
        boolean spinMini = spin && engine.tspinmini;
        boolean tSpinNormal = isT && spin && !spinMini;
        boolean spinClear = spin && lines > 0;
        boolean usedHold = engine.statistics.totalHoldUsed > lastLockHoldTotal[playerID];
        lastLockHoldTotal[playerID] = engine.statistics.totalHoldUsed;
        boolean noMoveRotate = engine.nowPieceMoveCount == 0 && engine.nowPieceRotateCount == 0;
        boolean garbageCleared = isGarbageCleared(engine.field);
        int comboCount = Math.max(0, engine.combo - 1);
        int minX = engine.nowPieceX;
        if (engine.nowPieceObject != null) minX += engine.nowPieceObject.getMinimumBlockX();
        boolean softdropHeld = engine.ctrl.isPress(engine.getDown());

        ReviveTask task = getActiveReviveTask();
        if (task != null) {
            switch (task.def.type) {
                case T_COMBO:
                    if (lines > 0) task.progress = Math.min(task.def.target, comboCount); else task.progress = 0;
                    break;
                case T_DOUBLE:
                    if (lines == 2) task.progress++;
                    break;
                case T_QUAD:
                    if (lines == 4) task.progress++;
                    break;
                case T_LINES:
                    task.progress += lines;
                    break;
                case T_OSINGLE:
                    if (isO && lines == 1) task.progress++;
                    break;
                case T_ODOUBLE:
                    if (isO && lines == 2) task.progress++;
                    break;
                case T_SZDOUBLE:
                    if (isSZ && lines == 2) task.progress++;
                    break;
                case T_LJTRIPLE:
                    if (isLJ && lines == 3) task.progress++;
                    break;
                case T_IHOLDLINES:
                    if (lines > 0 && engine.holdPieceObject != null && engine.holdPieceObject.id == Piece.PIECE_I) task.progress += lines;
                    break;
                case T_SINGLE_CONSEC:
                    if (lines == 1) task.progress++; else task.progress = 0;
                    break;
                case T_SINGLE_NOCOMBO:
                    if (lines > 0) {
                        if (comboCount >= 1) task.progress = 0;
                        else if (lines == 1) task.progress++;
                        else task.progress = 0;
                    }
                    break;
                case T_SPIN_CLEAR:
                    if (spin && lines > 0) task.progress++;
                    break;
                case T_TSPIN_SINGLE:
                    if (tSpinNormal && lines == 1) task.progress++;
                    break;
                case T_TSPIN_DOUBLE:
                    if (tSpinNormal && lines == 2) task.progress++;
                    break;
                case T_TSPIN_TRIPLE:
                    if (tSpinNormal && lines == 3) task.progress++;
                    break;
                case T_TSPIN_MINICLEAR:
                    if (isT && spinMini && lines > 0) task.progress++;
                    break;
                case T_SZSPIN_CLEAR:
                    if (isSZ && spinClear) task.progress++;
                    break;
                case T_LJSPIN_CLEAR:
                    if (isLJ && spinClear) task.progress++;
                    break;
                case T_ISPIN_CLEAR:
                    if (isI && spinClear) task.progress++;
                    break;
                case T_ISPIN_DOUBLE:
                    if (isI && spinClear && lines == 2) task.progress++;
                    break;
                case T_SZSPIN_TRIPLE:
                    if (isSZ && spinClear && lines == 3) task.progress++;
                    break;
                case T_LJSPIN_TRIPLE:
                    if (isLJ && spinClear && lines == 3) task.progress++;
                    break;
                case T_SZSPIN_CONSEC:
                    if (isSZ && spinClear && lines == 2) task.progress++; else task.progress = 0;
                    break;
                case T_LJSPIN_CONSEC:
                    if (isLJ && spinClear && lines == 2) task.progress++; else task.progress = 0;
                    break;
                case T_SZ_SINGLE_CONSEC:
                    if (isSZ && lines == 1) task.progress++; else task.progress = 0;
                    break;
                case T_TSPIN_DOUBLE_UP:
                    if (tSpinNormal && lines == 2 && dir == Piece.DIRECTION_UP) task.progress++;
                    break;
                case T_TSPIN_DTCOLUMN:
                    if (tSpinNormal && (lines == 2 || lines == 3)) {
                        int centerX = engine.nowPieceX + 1;
                        if (centerX == 0 || centerX == engine.field.getWidth() - 1) task.progress++;
                    }
                    break;
                case T_TSPIN_COMBO:
                    if (tSpinNormal && lines == 2 && comboCount >= 2) task.progress++;
                    break;
                case T_QUAD_COMBO:
                    if (lines == 4 && comboCount >= 2) task.progress++;
                    break;
                case T_SZLJ_SPIN:
                    if ((isSZ || isLJ) && spinClear) task.progress++;
                    break;
                case T_NOCLEARSPIN:
                    if (engine.tspin && lines == 0) task.progress++;
                    break;
                case T_IFLAT:
                    if (isI && lines == 1 && (dir == Piece.DIRECTION_UP || dir == Piece.DIRECTION_DOWN)) task.progress++;
                    break;
                case T_ICLEARSPAM:
                    if (isI && lines == 1 && noMoveRotate) task.progress++;
                    break;
                case T_O_CLEARSPAM:
                    if (isO && lines == 2 && noMoveRotate) task.progress++;
                    break;
                case T_PIECES:
                    task.progress++;
                    break;
                case T_SPAM:
                    if (noMoveRotate) task.progress++; else task.progress = 0;
                    break;
                case T_NOCLEAR:
                    if (lines == 0) task.progress++; else task.progress = 0;
                    break;
                case T_O_CONSEC:
                    if (isO) task.progress++; else task.progress = 0;
                    break;
                case T_ODOUBLE_CONSEC:
                    if (isO && lines == 2) task.progress++; else task.progress = 0;
                    break;
                case T_QUAD_CONSEC:
                    if (lines == 4) task.progress++; else task.progress = 0;
                    break;
                case T_DOUBLES_SAME_PIECE:
                    if (lines == 2) {
                        if (task.progress == 0) { task.data1 = pieceId; task.progress = 1; }
                        else if (pieceId == task.data1) task.progress++;
                        else { task.data1 = pieceId; task.progress = 1; }
                    }
                    break;
                case T_COLUMN_O:
                    if (isO && engine.nowPieceX == 0) task.progress++;
                    break;
                case T_HOLD_CONSEC:
                    if (usedHold) task.progress++; else task.progress = 0;
                    break;
                case T_NOHOLD:
                    if (usedHold) task.progress = 0; else task.progress++;
                    break;
                case T_NOHOLD_COMBO:
                    if (lines > 0) {
                        if (engine.combo <= 1) task.data0 = 0;
                        if (usedHold) task.data0 = 1;
                        if (task.data0 == 0) task.progress = Math.min(task.def.target, comboCount);
                        else task.progress = 0;
                    } else {
                        task.progress = 0;
                    }
                    break;
                case T_SINGLES_ONLY:
                    if (usedHold) task.progress = 0;
                    else if (lines == 1) task.progress++;
                    else if (lines > 1) task.progress = 0;
                    break;
                case T_LINES_NOTI:
                    if (lines > 0) {
                        if (isT || isI) task.progress = 0;
                        else task.progress += lines;
                    }
                    break;
                case T_T_NOROTATE:
                    if (isT) {
                        if (engine.nowPieceRotateCount == 0) task.progress++; else task.progress = 0;
                    }
                    break;
                case T_B2B:
                    task.progress = Math.min(task.def.target, b2b[playerID]);
                    break;
                case T_SPIN_BUCKETS:
                    if (spinClear) {
                        if (pieceId >= 0 && pieceId < 31) task.data0 |= (1 << pieceId);
                        task.progress = Integer.bitCount(task.data0);
                    }
                    break;
                case T_SPIN_CLEAR_COMBO:
                case T_COMBO_SPIN:
                    if (lines == 0) {
                        task.progress = 0;
                    } else {
                        if (engine.combo <= 1) task.progress = 0;
                        if (spinClear) task.progress++;
                    }
                    break;
                case T_LJ_GARBAGE:
                    if (isLJ && spinClear && garbageCleared) task.progress++;
                    break;
                case T_SZ_GARBAGE:
                    if (isSZ && spinClear && garbageCleared) task.progress++;
                    break;
                case T_OCLEAR:
                    if (isO) task.progress += lines;
                    break;
                case T_SOFTDROP:
                    if (softdropHeld) task.progress++; else task.progress = 0;
                    break;
                default:
                    break;
            }
            clampTask(task);
            advanceReviveTask();
        }
        checkReviveComplete();
    }

    private void setStartBgmlv(GameEngine engine) {
        bgmlv = 0;
    }

    private void setSpeed(GameEngine engine) {
        int playerID = engine.playerID;
        if (option_guideline[playerID]) {
            engine.speed.are = 6;
            if (mod_ms[playerID] == 2) {
                engine.speed.lineDelay = 45;
                engine.speed.areLine = 45;
            } else {
                engine.speed.lineDelay = 15;
                engine.speed.areLine = 15;
            }
            
        } else {
            engine.speed.are = 0;
            engine.speed.areLine = 0;
            if (mod_ms[playerID] == 2) {
                engine.speed.lineDelay = 70;
            } else {
                engine.speed.lineDelay = 0;
            }
        }
    }

    private void updateGravity(GameEngine engine) {
        int playerID = engine.playerID;
        if (mod_gv[playerID] == 2) {
            engine.speed.gravity = -1;
            engine.speed.lockDelay = GravRevLockDelay[current_floor];
        } else {
            float final_gv = (float)((0.02 + (0.0005 * (engine.statistics.time / 60.0))));
            if (mod_gv[playerID] == 1) {
                for (int i = 1; i <= current_floor; i++) {
                    final_gv += GravityBumps[i];
                }
                engine.speed.lockDelay = GravLockDelay[current_floor];
            }
            engine.speed.gravity = (int) (final_gv * engine.speed.denominator);
        }
    }

    private String returnModEnableStatus(int var) {
        switch (var) {
            case 0:
                return "OFF";
            case 1:
                return "ON";
            case 2:
                return "REVERSE";
            default:
                return "???";
        }
    }

    @Override
    public void renderSetting(GameEngine engine, int playerID) {
        if (engine.statc[4] == 0) {
            drawMenu(engine, playerID, receiver, 0, EventReceiver.COLOR_BLUE, 0, 
                "GUIDELINE", GeneralUtil.getONorOFF(option_guideline[playerID]),
                "EXPERT", returnModEnableStatus(mod_ex[playerID]),
                "NO HOLD", returnModEnableStatus(mod_nh[playerID]),
                "MESSINESS", returnModEnableStatus(mod_ms[playerID]),
                "GRAVITY", returnModEnableStatus(mod_gv[playerID]),
                "VOLATILITY", returnModEnableStatus(mod_vl[playerID]),
                "DOUBLE HOLE", returnModEnableStatus(mod_dh[playerID]),
                "INVISIBLE", returnModEnableStatus(mod_in[playerID]),
                "ALL SPIN", returnModEnableStatus(mod_as[playerID]),
                "DUO", returnModEnableStatus(mod_dp)
            );
        } else {
            receiver.drawMenuFont(engine, playerID, 3, 10, "WAIT", EventReceiver.COLOR_YELLOW);
        }
    }

    @Override 
    public boolean onSetting(GameEngine engine, int playerID) {
        if ((engine.owner.replayMode == false) && (engine.statc[4] == 0)) {
            int change = updateCursor(engine, 9, playerID);

            if (change != 0) {
                engine.playSE("change");

                switch (menuCursor) {
                   	case 0:
                        option_guideline[playerID] = !option_guideline[playerID];
                        break;
                   	case 1:
                        mod_ex[playerID] += change;
                        if (mod_ex[playerID] < 0) mod_ex[playerID] = 2;
                        if (mod_ex[playerID] > 2) mod_ex[playerID] = 0;
                        break;
                   	case 2:
                        mod_nh[playerID] += change;
                        if (mod_nh[playerID] < 0) mod_nh[playerID] = 2;
                        if (mod_nh[playerID] > 2) mod_nh[playerID] = 0;
                        break;
                   	case 3:
                        mod_ms[playerID] += change;
                        if (mod_ms[playerID] < 0) mod_ms[playerID] = 2;
                        if (mod_ms[playerID] > 2) mod_ms[playerID] = 0;
                        break;
                   	case 4:
                        mod_gv[playerID] += change;
                        if (mod_gv[playerID] < 0) mod_gv[playerID] = 2;
                        if (mod_gv[playerID] > 2) mod_gv[playerID] = 0;
                        break;
                   	case 5:
                        mod_vl[playerID] += change;
                        if (mod_vl[playerID] < 0) mod_vl[playerID] = 2;
                        if (mod_vl[playerID] > 2) mod_vl[playerID] = 0;
                        break;
                   	case 6:
                        mod_dh[playerID] += change;
                        if (mod_dh[playerID] < 0) mod_dh[playerID] = 2;
                        if (mod_dh[playerID] > 2) mod_dh[playerID] = 0;
                        break;
                   	case 7:
                        mod_in[playerID] += change;
                        if (mod_in[playerID] < 0) mod_in[playerID] = 2;
                        if (mod_in[playerID] > 2) mod_in[playerID] = 0;
                        break;
                   	case 8:
                        mod_as[playerID] += change;
                        if (mod_as[playerID] < 0) mod_as[playerID] = 2;
                        if (mod_as[playerID] > 2) mod_as[playerID] = 0;
                        break;
                   	case 9:
                        mod_dp += change;
                        if (mod_dp < 1) mod_dp = 2;
                        if (mod_dp > 2) mod_dp = 1;
                        break;
                }
            }

            if (engine.ctrl.isPush(Controller.BUTTON_A) && (menuTime >= 5)) {
                engine.playSE("decide");
                owner.bgmStatus.bgm = current_floor - 1;
                savePlayerSetting(engine, owner.modeConfig);
                receiver.saveModeConfig(owner.modeConfig);
                engine.statc[4] = 1;
            }

            if (engine.ctrl.isPush(Controller.BUTTON_B))  {
                engine.quitflag = true;
            }

            menuTime++;
        } else if (engine.statc[4] == 0) {
            menuTime++;
            menuCursor = -1;

            if (menuTime >= 60) {
                owner.bgmStatus.bgm = current_floor - 1;
                return false;
            }
        } else {
            // Start only when all players are ready
            boolean allReady = true;
            for (int i = 0; i < MAX_PLAYERS; i++) {
                if ((owner.engine[i] == null) || (owner.engine[i].statc[4] != 1)) {
                    allReady = false;
                    break;
                }
            }

            if (allReady && (playerID == MAX_PLAYERS - 1)) {
                for (int i = 0; i < MAX_PLAYERS; i++) {
                    owner.engine[i].stat = GameEngine.Status.READY;
                    owner.engine[i].resetStatc();
                }
            } else if (engine.ctrl.isPush(Controller.BUTTON_B)) {
                engine.statc[4] = 0;
            }
        }
        
        return true;
    }

    @Override
    public boolean onReady(GameEngine engine, int playerID) {
        return false;
    }

    @Override
    public void startGame(GameEngine engine, int playerID) {
        engine.comboType = GameEngine.COMBO_TYPE_NORMAL;
        engine.tspinEnable = true;
        engine.useAllSpinBonus = true;
        engine.b2bEnable = true;
        // engine.field.addHurryupFloor(10, engine.getSkin());
        lastHole[playerID] = engine.random.nextInt(engine.field.getWidth());
        setSpeed(engine);
        if (mod_nh[playerID] > 0) {
            engine.ruleopt.holdEnable = false;
        } else {
            engine.ruleopt.holdEnable = true;
        }
        if (mod_as[playerID] == 2) {
            for (int i = 0; i < 10; i++) {
                // engine.field.addSingleHoleGarbage(engine.random.nextInt(engine.field.getWidth()), PLAYER_COLOR_BLOCK, engine.getSkin(), 1);
                recieveInstantAttack(engine, 1);
            }
        }
        if (mod_in[playerID] > 0) {
            if (mod_in[playerID] == 2) {
                engine.blockHidden = 30;
                engine.blockHiddenAnim = true;
                for (int i = 0; i < 3; i++) {
                    // engine.field.addSingleHoleGarbage(engine.random.nextInt(engine.field.getWidth()), PLAYER_COLOR_BLOCK, engine.getSkin(), 1);
                    recieveInstantAttack(engine, 1);
                }
            } else if (mod_in[playerID] == 1) {
                engine.blockHidden = 300;
                engine.blockHiddenAnim = true;
            }
        }
        current_permanent_lines[playerID] = 0;
        next_permanent_line_delay[playerID] = 0;
        backfirePending[playerID] = 0;
        lastHoldTotal[playerID] = engine.statistics.totalHoldUsed;
        lastRotateTotal[playerID] = engine.statistics.totalPieceRotate;
        lastLockHoldTotal[playerID] = engine.statistics.totalHoldUsed;
        alive[playerID] = true;
        dead[playerID] = false;
        waitingRevive[playerID] = false;
        game_started = true;
        owner.bgmStatus.bgm = 0;
    }

    @Override
    public void renderLast(GameEngine engine, int playerID) {
        if (owner.menuOnly) return;

        receiver.drawScoreFont(engine, playerID, 0, 0, "TOWER CLIMBER");
        receiver.drawScoreFont(engine, playerID, 0, 1, "MODE IS WIP");

        if ((engine.stat == GameEngine.Status.SETTING) || ((engine.stat == GameEngine.Status.RESULT) && (owner.replayMode == false))) {}
        else {
            if (playerID == 0 && ((reviveTargetPlayer >= 0) || dead[0] || dead[1])) {
                renderRevivePanel(engine);
            }

            int time = gameTime;
            float pps = 0f;
            if (gameTime > 0) {
                long pieces = engine.statistics.totalPieceLocked;
                if (owner.engine != null && owner.engine.length > 1 && owner.engine[1 - playerID] != null) {
                    pieces += owner.engine[1 - playerID].statistics.totalPieceLocked;
                }
                pps = (float)(pieces * 60.0) / (float)gameTime;
            }

            if (!(playerID == 0 && ((reviveTargetPlayer >= 0) || dead[0] || dead[1]))) {
                receiver.drawScoreFont(engine, playerID, 0, 3, "KO'S", EventReceiver.COLOR_BLUE);
                receiver.drawScoreFont(engine, playerID, 0, 4, String.valueOf(kos));
            }
            
            receiver.drawScoreFont(engine, playerID, 0, 6, "PPS", EventReceiver.COLOR_BLUE);
            receiver.drawScoreFont(engine, playerID, 0, 7, String.format("%.2f", pps));
            
            receiver.drawScoreFont(engine, playerID, 0, 9, "ATTACK", EventReceiver.COLOR_BLUE);
            float attackPerMin = (time > 0) ? (float)(garbageSent * 3600.0) / (float)time : 0f;
            receiver.drawScoreFont(engine, playerID, 0, 10, String.format("%d, %.2f/M", garbageSent, attackPerMin));
            
            receiver.drawScoreFont(engine, playerID, 0, 12, "TIME", EventReceiver.COLOR_BLUE);
            receiver.drawScoreFont(engine, playerID, 0, 13, GeneralUtil.getTime(time));
            
            receiver.drawScoreFont(engine, playerID, 0, 15, "B2B", EventReceiver.COLOR_BLUE);
            receiver.drawScoreFont(engine, playerID, 4, 15, "1P", EventReceiver.COLOR_RED);
            receiver.drawScoreFont(engine, playerID, 7, 15, "|", EventReceiver.COLOR_WHITE);
            receiver.drawScoreFont(engine, playerID, 9, 15, "2P", EventReceiver.COLOR_BLUE);
            receiver.drawScoreFont(engine, playerID, 4, 16, String.valueOf(b2b[0]), getB2bColor(0));
            receiver.drawScoreFont(engine, playerID, 7, 16, "|", EventReceiver.COLOR_WHITE);
            receiver.drawScoreFont(engine, playerID, 9, 16, String.valueOf(b2b[1]), getB2bColor(1));
            
            receiver.drawScoreFont(engine, playerID, 0, 18, "FLOOR", EventReceiver.COLOR_BLUE);
            receiver.drawScoreFont(engine, playerID, 6, 18, String.format("%d", current_floor));
            
            receiver.drawScoreFont(engine, playerID, 0, 19, "ALT", EventReceiver.COLOR_BLUE);
            receiver.drawScoreFont(engine, playerID, 4, 19, String.format("%.1f", altitude), isHeightLocked() ? EventReceiver.COLOR_RED : EventReceiver.COLOR_WHITE);
            

            String rank_str = String.format("%d %.1f/%d", speed_rank, speed_exp, 4 * speed_rank);
            receiver.drawScoreFont(engine, playerID, 0, 21, rank_str);

            if((lastEvent[playerID] != EVENT_NONE)) { // && (scgettime < 120)
                String strPieceName = Piece.getPieceName(lastPiece[playerID]);
            
                switch(lastEvent[playerID]) {
                case EVENT_SINGLE:
                    receiver.drawMenuFont(engine, playerID, 2, 21, ((mod_as[playerID] == 2) ? "VOID" : "SINGLE"), EventReceiver.COLOR_DARKBLUE);
                    break;
                case EVENT_DOUBLE:
                    receiver.drawMenuFont(engine, playerID, 2, 21, "DOUBLE", EventReceiver.COLOR_BLUE);
                    break;
                case EVENT_TRIPLE:
                    receiver.drawMenuFont(engine, playerID, 2, 21, "TRIPLE", EventReceiver.COLOR_GREEN);
                    break;
                case EVENT_FOUR:
                    if(b2b[playerID] > 0) receiver.drawMenuFont(engine, playerID, 3, 21, "FOUR", EventReceiver.COLOR_RED);
                    else receiver.drawMenuFont(engine, playerID, 3, 21, "FOUR", EventReceiver.COLOR_ORANGE);
                    break;
                case EVENT_TSPIN_SINGLE_MINI:
                    if(b2b[playerID] > 0) receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-MINI-S", EventReceiver.COLOR_RED);
                    else receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-MINI-S", EventReceiver.COLOR_ORANGE);
                    break;
                case EVENT_TSPIN_SINGLE:
                    if(b2b[playerID] > 0) receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-SINGLE", EventReceiver.COLOR_RED);
                    else receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-SINGLE", EventReceiver.COLOR_ORANGE);
                    break;
                case EVENT_TSPIN_DOUBLE_MINI:
                    if(b2b[playerID] > 0) receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-MINI-D", EventReceiver.COLOR_RED);
                    else receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-MINI-D", EventReceiver.COLOR_ORANGE);
                    break;
                case EVENT_TSPIN_DOUBLE:
                    if(b2b[playerID] > 0) receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-DOUBLE", EventReceiver.COLOR_RED);
                    else receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-DOUBLE", EventReceiver.COLOR_ORANGE);
                    break;
                case EVENT_TSPIN_TRIPLE:
                    if(b2b[playerID] > 0) receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-TRIPLE", EventReceiver.COLOR_RED);
                    else receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-TRIPLE", EventReceiver.COLOR_ORANGE);
                    break;
                case EVENT_TSPIN_EZ:
                    if(b2b[playerID] > 0) receiver.drawMenuFont(engine, playerID, 3, 21, "EZ-" + strPieceName, EventReceiver.COLOR_RED);
                    else receiver.drawMenuFont(engine, playerID, 3, 21, "EZ-" + strPieceName, EventReceiver.COLOR_ORANGE);
                    break;
                }
            
                if (lastCombo[playerID] >= 2) {
                    receiver.drawMenuFont(engine, playerID, 2, 22, (lastCombo[playerID] - 1) + "COMBO", EventReceiver.COLOR_CYAN);
                }
            }
            if (garbage[playerID] > 0) {
                int x = receiver.getFieldDisplayPositionX(engine, playerID);
                int y = receiver.getFieldDisplayPositionY(engine, playerID);
                int fontColor = EventReceiver.COLOR_WHITE;

                if (garbage[playerID] >= 1) fontColor = EventReceiver.COLOR_YELLOW;
                if (garbage[playerID] >= 3) fontColor = EventReceiver.COLOR_ORANGE;
                if (garbage[playerID] >= 4) fontColor = EventReceiver.COLOR_RED;

                String strTempGarbage = String.format("%5d", garbage[playerID]);
                receiver.drawDirectFont(engine, playerID, x + 96, y + 372, strTempGarbage, fontColor);
            }

            renderFatigueText(engine, playerID);
        }
    }

    private int getB2bColor(int playerID) {
        int color = (mod_as[playerID] != 2) ? EventReceiver.COLOR_RED : EventReceiver.COLOR_PINK;
        if (b2b[playerID] < 4) {
            color = EventReceiver.COLOR_WHITE;
        } else if (b2b[playerID] < 8) {
            color = EventReceiver.COLOR_CYAN;
            if (mod_as[playerID] == 2) {
                color = EventReceiver.COLOR_PURPLE;
            }
        } else if (b2b[playerID] < 12) {
            color = EventReceiver.COLOR_GREEN;
            if (mod_as[playerID] == 2) {
                color = EventReceiver.COLOR_PURPLE;
            }
        } else if (b2b[playerID] < 24) {
            color = EventReceiver.COLOR_YELLOW;
            if (mod_as[playerID] == 2) {
                color = EventReceiver.COLOR_PURPLE;
            }
        }
        return color;
    }

    private void renderRevivePanel(GameEngine engine) {
        int x = receiver.getScoreDisplayPositionX(engine, 0);
        int y = receiver.getScoreDisplayPositionY(engine, 0) + 3 * 16;
        boolean hasWaitingDead = reviveTargetPlayer >= 0;
        boolean permanentDead = dead[0] || dead[1];
        if (!hasWaitingDead && !permanentDead) return;

        if (hasWaitingDead) {
            advanceReviveTask();
            receiver.drawDirectFont(engine, 0, x, y,
                    "REVIVE " + (reviveTargetPlayer + 1) + "P  DIFF " + revives,
                    EventReceiver.COLOR_YELLOW, 0.5f);
            int row = 1;
            for (int i = reviveActiveTask; i < reviveTaskCount; i++) {
                ReviveTask task = reviveTasks[i];
                if (task == null) continue;
                int shownProgress = isTimeTaskType(task.def.type) ? task.progress / 60 : task.progress;
                int color = (i == reviveActiveTask) ? EventReceiver.COLOR_YELLOW : EventReceiver.COLOR_WHITE;
                receiver.drawDirectFont(engine, 0, x, y + 8 * row,
                        task.def.text + "  " + shownProgress + "/" + task.def.target,
                        color, 0.5f);
                row++;
            }
        } else {
            receiver.drawDirectFont(engine, 0, x, y, "REVIVE DISABLED", EventReceiver.COLOR_RED, 0.5f);
        }
    }


    @Override
    public boolean onMove(GameEngine engine, int playerID) {
        return super.onMove(engine, playerID);
    }

    private int getFloorLevel(GameEngine engine, float alt) {
        for (int i = 0; i < tableFloors.length; i++) {
            if (alt < tableFloors[i]) {
                return i;
            }
        }
        return tableFloors.length;
    }

    private float getSpeedCap(GameEngine engine, float alt) {
        float t = tableFloors[getFloorLevel(engine, alt)] - alt;
        float speed_cap = Math.max(0, Math.min(1, (float)(t / 5 - 0.2)));
        return speed_cap;
    }

    private void updateSharedClimb(GameEngine engine) {
        int time = gameTime;
        int rank = speed_rank;
        boolean heightLocked = isHeightLocked();

        if (time >= speed_rank_locked_until) {
            int leakSpeed = 3;
            if (mod_ex[0] > 0) {
                leakSpeed = 5;
            }
            float deduce = leakSpeed * (rank * rank + rank) / 3600.0f;
            speed_exp -= deduce;
        }

        // climbing related
        float nextRankXP = 4 * rank;
        float storedXP = 4 * (rank - 1);
        if (speed_exp < 0) {
            if (rank <= 1) {
                speed_exp = 0;
            } else {
                speed_exp += storedXP;
                last_rank_change_was_promote = false;
                rank--;
                engine.playSE("regret");
            }
        } else if (speed_exp >= nextRankXP) {
            if (mod_dp == 2 && rank >= 4) {
                speed_exp = nextRankXP;           
            } else {
                speed_exp -= nextRankXP;
                last_rank_change_was_promote = true;
                speed_rank_locked_until = time + Math.max(60, 60 * (5 - promotion_fatigue));
                promotion_fatigue++;
                rank++;
                engine.playSE("cool");
            }
        }

        if (last_rank_change_was_promote && speed_exp >= 2 * (rank - 1)) {
            promotion_fatigue = 0;
        }

        if (mod_dp == 2 && rank > 4) rank = 4;
        speed_rank = (int)(rank + speed_exp / (4 * rank));
        if (mod_dp == 2 && speed_rank > 4) speed_rank = 4;

        if (hyperspeed) {
            if (speed_rank <= 6) hyperspeed = false;
        } else {
            if (current_floor >= 0 && current_floor < SpeedrunReq.length
                    && speed_rank >= SpeedrunReq[current_floor] && SpeedrunReq[current_floor] > 0) {
                hyperspeed = true;
            }
        }

        float o = altitude;
        int floor = getFloorLevel(engine, o);

        if (!heightLocked) {
            if (mod_ex[0] == 2) {
                altitude = Math.max(tableFloors[floor - 1], (float)(o - 0.05 * (floor * floor + floor + 10) / 60));
            } else {
                altitude += 0.25 * rank / 60 * getSpeedCap(engine, o);
            }

            if (altitude_bonus > 0) {
                if (altitude_bonus <= 0.05f) {
                    altitude += altitude_bonus;
                    altitude_bonus = 0;
                } else {
                    float delta = Math.min(10, (float)(0.1 * altitude_bonus));
                    altitude += delta;
                    altitude_bonus -= delta;
                }
            }
        }

        if (current_floor < floor) {
            engine.playSE("levelup");
        }
        current_floor = floor;

        if (floor >= 10 && hyperspeed) {
            hyperspeed = false;
            engine.playSE("excellent");
        }
        if (hyperspeed) {
            owner.bgmStatus.bgm = 10;
        } else {
            owner.bgmStatus.bgm = current_floor - 1;
        }

        if (mod_dp == 2 && !r2pReviveDifficultyApplied && time >= return_frames_by_minutes(4.5f)) {
            revives += 3;
            r2pReviveDifficultyApplied = true;
        }

        setTimeFatigue();
    }

    @Override
    public void onLast(GameEngine engine, int playerID) {
        if (game_started && playerID == 0) {
            gameTime++;
            updateSharedClimb(engine);
        }

        if (game_started) {
            if (hyperspeed) {
                engine.framecolor = GameEngine.FRAME_COLOR_YELLOW;
            } else {
                engine.framecolor = GameEngine.FRAME_COLOR_BLUE;
            }

            if (alive[playerID]) {
                // Garbage related
                setGarbageMesiness(playerID);
                if (garbage_rising_amount[playerID] > 0) {
                    garbage_inteval[playerID] = Math.max(0, --garbage_inteval[playerID]);
                    if (garbage_inteval[playerID] <= 0) {
                        if (getTotalAmount(playerID) <= 0) {
                            garbage_rising_amount[playerID] = 0;
                        } else {
                            garbagerising(engine, 1);
                            garbage_rising_amount[playerID]--;
                        }
                        garbage_inteval[playerID] = 6;
                    }
                }

                // Fatigue
                addPermanentLine(engine, playerID);

                // Revive tasks
                updateReviveTasksFrame(engine, playerID);
            }
        }

        updateGravity(engine);
        if (garbageEntries[playerID] != null) garbage[playerID] = getTotalAmount(playerID);
    }

    @Override 
    public void calcScore(GameEngine engine, int playerID, int lines) {
        int rawLines = lines;
        boolean current_tspin = engine.tspin;
        // Attack
        if (lines > 0) {
            as_last_spin_zero[playerID] = false;
            int pts = 0;

            if (engine.tspin) {
                if(engine.tspinez) {
                    lastEvent[playerID] = EVENT_TSPIN_EZ;
                } else if (lines == 1) {
                    if (engine.tspinmini) {
                        lastEvent[playerID] = EVENT_TSPIN_SINGLE_MINI;
                    } else {
                        pts += 2;
                        lastEvent[playerID] = EVENT_TSPIN_SINGLE;
                    }
                } else if (lines == 2) {
                    if (engine.tspinmini) {
                        lastEvent[playerID] = EVENT_TSPIN_DOUBLE_MINI;
                    } else {
                        pts += 4;
                        lastEvent[playerID] = EVENT_TSPIN_DOUBLE;
                    }
                } else if (lines == 3) {
                    if (engine.tspinmini) {
                        lastEvent[playerID] = EVENT_TSPIN_TRIPLE_MINI;
                    } else {
                        pts += 6;
                        lastEvent[playerID] = EVENT_TSPIN_TRIPLE;
                    }
                }
            } else {
                if (mod_as[playerID] == 2) {
                    lines = 1;
                }
                if (lines == 1) {
                    if (mod_ex[playerID] == 0 && (engine.combo - 1 <= 0)) {
                        pts += 1;
                    }
                    lastEvent[playerID] = EVENT_SINGLE;
                } else if (lines == 2) {
                    pts += 1;
                    lastEvent[playerID] = EVENT_DOUBLE;
                } else if (lines == 3) {
                    pts += 2;
                    lastEvent[playerID] = EVENT_TRIPLE;
                } else if (lines == 4) {
                    pts += 4;
                    lastEvent[playerID] = EVENT_FOUR;
                }
            }

            // B2B
            if (engine.b2b) {
                b2b[playerID] += 1;
                pts += 1;
            } else {
                int b2b_surge = b2b[playerID];
                if (b2b[playerID] < 4) {
                    b2b_surge = 0;
                } else if (mod_as[playerID] != 2) {
                    b2b_surge = Math.max(0, b2b_surge - 3);
                }
                pts += b2b_surge;
                b2b[playerID] = 0;
            }

            // Combo
            if (engine.comboType != GameEngine.COMBO_TYPE_DISABLE) {
                int cmbindex = engine.combo - 1;
                if (cmbindex < 0) cmbindex = 0;
                if (cmbindex >= COMBO_ATTACK_TABLE.length) cmbindex = COMBO_ATTACK_TABLE.length - 1;
                pts += COMBO_ATTACK_TABLE[cmbindex];
                lastCombo[playerID] = engine.combo;
            }

            // All Clear
            if ((lines >= 1) && (engine.field.isEmpty())) {
                engine.playSE("bravo");
                pts += 3;
                b2b[playerID] += 1;
            }

            // Attack lines count
            garbageSent += pts;
            lastPiece[playerID] = engine.nowPieceObject.id;

            // Cancelling
            int original_attack = pts;
            int cancelled = 0;
            if (mod_dh[playerID] != 2 && garbage[playerID] > 0) {
                cancelled = garbagecancel(engine, pts);
                pts = original_attack - cancelled;
                resetNoCancelTasks(playerID);
            }

            if (pts > 0) {
                sendAttack(engine, pts);
            }

            applyBackfire(engine, playerID, original_attack);

            if (cancelled > 0 && mod_ex[playerID] == 0) {
                speed_exp += cancelled + 0.05;
            }

            if (mod_ex[playerID] == 0) {
                speed_exp += Math.min(lines, 2) + 0.05;
            }
        } 

        if (lines <= 0) {
            if (engine.tspin) {
                
                if (mod_as[playerID] != 0) {
                    lastEvent[playerID] = EVENT_TSPIN_ZERO;
                    if (current_tspin == as_last_spin_zero[playerID]) {
                        switch (mod_as[playerID]) {
                            case 1:
                                engine.field.addSingleHoleGarbage(engine.random.nextInt(engine.field.getWidth()), PLAYER_COLOR_BLOCK, engine.getSkin(), 1);
                                break;
                            case 2:
                                for (int i = 0; i < 20; i++) {
                                    engine.field.addSingleHoleGarbage(engine.random.nextInt(engine.field.getWidth()), PLAYER_COLOR_BLOCK, engine.getSkin(), 1);
                                }
                                break;
                        }
                    }
                    as_last_spin_zero[playerID] = true;
                    as_previous_action[playerID] = EVENT_TSPIN_ZERO;
                }
            }
            
            if (garbage[playerID] > 0) {
                if (mod_ex[playerID] != 0) {
                    garbagerising(engine, 8);
                } else {
                    garbage_rising_amount[playerID] = Math.min(garbage_rising_amount[playerID] + 8, getTotalAmount(playerID));
                }
            }
            if (mod_as[playerID] == 0) {
                lastEvent[playerID] = EVENT_NONE;
            }
        }

        if (mod_as[playerID] != 0 && lastEvent[playerID] != EVENT_NONE) {
            int clear_piece = lastPiece[playerID];
            switch (mod_as[playerID]) {
                case 1:
                    if (lines > 0) {
                        if (as_previous_action[playerID] == lastEvent[playerID]) {
                            if (engine.tspin) {
                                if (clear_piece == as_previous_action_piece[playerID]) {
                                    engine.field.addSingleHoleGarbage(engine.random.nextInt(engine.field.getWidth()), PLAYER_COLOR_BLOCK, engine.getSkin(), 1);
                                }
                            } else {
                                engine.field.addSingleHoleGarbage(engine.random.nextInt(engine.field.getWidth()), PLAYER_COLOR_BLOCK, engine.getSkin(), 1);
                            }
                        }
                    }
                    break;
                case 2:
                    if (lines > 0) {
                        if (as_previous_action[playerID] == lastEvent[playerID]) {
                            if (engine.tspin) {
                                for (int i = 0; i < 20; i++) {
                                    engine.field.addSingleHoleGarbage(engine.random.nextInt(engine.field.getWidth()), PLAYER_COLOR_BLOCK, engine.getSkin(), 1);
                                }
                            } else {
                                for (int i = 0; i < 20; i++) {
                                    engine.field.addSingleHoleGarbage(engine.random.nextInt(engine.field.getWidth()), PLAYER_COLOR_BLOCK, engine.getSkin(), 1);
                                }
                            }
                        }
                    }
                    break;
            }
            as_previous_action[playerID] = lastEvent[playerID];
            as_previous_action_piece[playerID] = lastPiece[playerID];
        }

        updateReviveTasksOnLock(engine, playerID, rawLines);
    }

    @Override
    public boolean onGameOver(GameEngine engine, int playerID) {
        if (!game_started) return false;
        if (waitingRevive[playerID]) return true;
        if (dead[playerID]) return true;

        dead[playerID] = true;
        alive[playerID] = false;
        int other = 1 - playerID;
        if (alive[other] && canRevive()) {
            waitingRevive[playerID] = true;
            engine.playSE("died");
            startReviveTasks(other, playerID);
            return true;
        }

        if (alive[other]) {
            engine.playSE("died");
            return true;
        }

        endDuoRound();
        return false;
    }

    @Override
    public void renderGameOver(GameEngine engine, int playerID) {
        if (!waitingRevive[playerID] && !dead[playerID]) return;
        int x = receiver.getFieldDisplayPositionX(engine, playerID);
        int y = receiver.getFieldDisplayPositionY(engine, playerID);
        if (waitingRevive[playerID]) {
            receiver.drawDirectFont(engine, playerID, x + 24, y + 196, "WAITING FOR REVIVE", EventReceiver.COLOR_RED, 0.5f);
        } else {
            receiver.drawDirectFont(engine, playerID, x + 24, y + 196, "REVIVE DISABLED", EventReceiver.COLOR_RED, 0.5f);
        }
    }

    @Override
    public void renderResult(GameEngine engine, int playerID) {
        drawResult(engine, playerID, receiver, 0, EventReceiver.COLOR_BLUE, "ALTITUDE", String.format("%10.1f", altitude));
        drawResult(engine, playerID, receiver, 2, EventReceiver.COLOR_BLUE, "FLOOR", String.format("%10d", current_floor));
        drawResult(engine, playerID, receiver, 4, EventReceiver.COLOR_BLUE, "MODS", "WIP");
        drawResultStats(engine, playerID, receiver, 6, EventReceiver.COLOR_BLUE, Statistic.TIME);
    }

    @Override
    public void saveReplay(GameEngine engine, int playerID, CustomProperties prop) {
        saveSetting(prop);
    }
}
