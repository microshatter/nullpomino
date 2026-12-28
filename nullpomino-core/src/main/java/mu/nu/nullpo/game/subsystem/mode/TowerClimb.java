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
import mu.nu.nullpo.game.component.Piece;

import org.apache.log4j.Logger;

public class TowerClimb extends AbstractMode {
    static final Logger log = Logger.getLogger(TowerClimb.class);

    private static final int CURRENT_VERSION = 1;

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

    // Game Stats
    private int kos;

    private int bgmlv;

    // Garbage
    private int garbage;
    private int garbageSent;
    private List<Integer> garbageEntries;
    private int lastHole;
    private int garbage_inteval;
    private int garbage_rising_amount;
    private float per_line_change;
    private float per_group_change;

    private int lastEvent;
    private int lastCombo;
    private int lastPiece;

    private int b2b;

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

    // Mods
    // 0 = disabled, 1 = enabled, 2 = reverse
    private int mod_ex; // Expert
    private int mod_nh; // No Hold
    private int mod_ms; // Messiness
    private int mod_gv; // Gravity
    private int mod_vl; // Volatility
    private int mod_dh; // Double Hole
    private int mod_in; // Invisible
    private int mod_as; // All Spin

    private int as_previous_action;
    private int as_previous_action_piece;
    private boolean as_last_spin_zero;

    // Fatigue
    private int fatigue_permanent_lines;
    private int current_permanent_lines;
    private float fatigue_damage_multipier;
    private int next_permanent_line_delay;

    private int version;

    private boolean option_guideline;

    private boolean game_started;

    // Game Engine Helper Functions
    private int return_frames_by_seconds(int seconds) {
        return seconds * 60;
    }
    
    private int return_frames_by_seconds(Float seconds) {
        return (int) (seconds * 60);
    }
    
    private int return_frames_by_seconds(Double seconds) {
        return (int) (seconds * 60);
    }
    
    private int return_frames_by_minutes(int minutes) {
        return minutes * 3600;
    }
    
    private int return_frames_by_minutes(Float minutes) {
        return (int) (minutes * 3600);
    }
    
    private int return_frames_by_minutes(Double minutes) {
        return (int) (minutes * 3600);
    }

    @Override
    public String getName() {
        return "TOWER CLIMB";
    }

    @Override
    public void playerInit(GameEngine engine, int playerID) {
        // Base Engine loader
        owner = engine.owner;
        receiver = engine.owner.receiver;

        garbageSent = 0;
        garbage = 0;
        garbage_inteval = 6;
        garbage_rising_amount = 0;
        altitude = 0.0f;
        speed_rank = 1;
        speed_exp = 0;
        kos = 0;
        b2b = 0;
        lastEvent = EVENT_NONE;
        as_previous_action = EVENT_NONE;
        as_previous_action_piece = 0;
        last_rank_change_was_promote = false;
        promotion_fatigue = 0;
        speed_rank_locked_until = 0;
        garbageEntries = new ArrayList<>();
        current_floor = 1;
        game_started = false;
        hyperspeed = false;

        if (owner.replayMode) {
            loadSetting(owner.replayProp);
        } else {
            version = CURRENT_VERSION;
            loadSetting(owner.modeConfig);
        }
    }

    protected void loadSetting(CustomProperties prop) {
        option_guideline = prop.getProperty("towerclimb.guideline", false);
        mod_ex = prop.getProperty("towerclimb.modEX", 0);
        mod_nh = prop.getProperty("towerclimb.modNH", 0);
        mod_ms = prop.getProperty("towerclimb.modMS", 0);
        mod_gv = prop.getProperty("towerclimb.modGV", 0);
        mod_vl = prop.getProperty("towerclimb.modVL", 0);
        mod_dh = prop.getProperty("towerclimb.modDH", 0);
        mod_in = prop.getProperty("towerclimb.modIN", 0);
        mod_as = prop.getProperty("towerclimb.modAS", 0);
    }

    protected void saveSetting(CustomProperties prop) {
        prop.setProperty("towerclimb.guideline", option_guideline);
        prop.setProperty("towerclimb.modEX", mod_ex);
        prop.setProperty("towerclimb.modNH", mod_nh);
        prop.setProperty("towerclimb.modMS", mod_ms);
        prop.setProperty("towerclimb.modGV", mod_gv);
        prop.setProperty("towerclimb.modVL", mod_vl);
        prop.setProperty("towerclimb.modDH", mod_dh);
        prop.setProperty("towerclimb.modIN", mod_in);
        prop.setProperty("towerclimb.modAS", mod_as);
    }
    
    private void sendAttack(GameEngine engine, int amount) {
        if (amount <= 0) return;
        float alt_add = 0.25f * speed_rank * amount;

        altitude_bonus += alt_add;
        speed_exp += amount + 0.05;
    }
        
    private void recieveAttack(GameEngine engine, int amount) {
        if (amount <= 0) return;
        garbageEntries.add(amount);
        garbage += amount;
        if (garbage >= 4) {
            engine.playSE("danger");
        }
    }
        
    private void recieveInstantAttack(GameEngine engine, int amount) {
        if (amount <= 0) return;
        garbageEntries.add(amount);
        garbage += amount;
        if (garbage >= 4) {
            engine.playSE("danger");
        }
    }

    private int garbagecancel(GameEngine engine, int amount) {
        int remaining_lines = amount;
        int cancelled = 0;
        while (getTotalAmount(engine) > 0 && remaining_lines > 0) {
            cancelled++;
            remaining_lines--;
            int groupGarbageRemain = garbageEntries.get(0) - 1;
            garbageEntries.set(0, groupGarbageRemain);
            if (groupGarbageRemain <= 0) {
                garbageEntries.removeFirst();
                lastHole = engine.random.nextInt(engine.field.getWidth());
            }
        }
        garbage = getTotalAmount(engine);
        return cancelled;
    }

    private void garbagerising(GameEngine engine, int lines) {
        // sorry, current garbage rising rule is Tetra League ruleset
        int remaining_lines = lines;
        while (getTotalAmount(engine) > 0 && remaining_lines > 0) {
            engine.field.addSingleHoleGarbage(lastHole, PLAYER_COLOR_BLOCK, engine.getSkin(), 1);
            remaining_lines -= 1;
            int groupGarbageRemain = garbageEntries.get(0) - 1;
            garbageEntries.set(0, groupGarbageRemain);
            if (groupGarbageRemain <= 0) {
                garbageEntries.removeFirst();
                lastHole = engine.random.nextInt(engine.field.getWidth());
            }
        }
        garbage = getTotalAmount(engine);
        engine.playSE("garbage");
    }

    private void garbagerisingQP(GameEngine engine, int lines) {
        int remaining_lines = lines;
        while (getTotalAmount(engine) > 0 && remaining_lines > 0) {
            engine.field.addSingleHoleGarbage(lastHole, PLAYER_COLOR_BLOCK, engine.getSkin(), 1);
            remaining_lines -= 1;
            int groupGarbageRemain = garbageEntries.get(0) - 1;
            garbageEntries.set(0, groupGarbageRemain);
            if (engine.random.nextFloat(1.0f) <= per_line_change) {
                lastHole = engine.random.nextInt(engine.field.getWidth());
            }
            if (groupGarbageRemain <= 0) {
                garbageEntries.removeFirst();
                if (engine.random.nextFloat(1.0f) <= per_group_change) {
                    lastHole = engine.random.nextInt(engine.field.getWidth());
                }
            }
        }
        garbage = getTotalAmount(engine);
        engine.playSE("garbage");
    }

    private int getTotalAmount(GameEngine engine) {
        int amount = 0;
        for (int i = 0; i < garbageEntries.size(); i++) {
            amount += garbageEntries.get(i);
        }
        return amount;
    }

    private void setGarbageMesiness(GameEngine engine) {
        int time = engine.statistics.time;
        float x = 0.0f;
        float y = 0.0f;
        if (mod_ex > 0) {
            x = current_floor * 0.05f;
        } else {
            x = current_floor * 0.03f;
        }
        if (mod_ms > 0) {
            if (mod_ms == 1) {
                x += 0.25f;
            } else if (mod_ms == 2) {
                x += 1;
            }
        }
        if (mod_as == 2) {
            x += 0.3f;
        }
        if (mod_ex == 2 && time >= return_frames_by_minutes(11.0f)) {
            x = 1.0f;
            y = 1.0f;
        }
        per_line_change = x;
        per_group_change = y;
    }

    private void setTimeFatigue(GameEngine engine) {
        int time = engine.statistics.time;
        int perm_lines = 0;
        float damage_multipier = 1.0f;
        
        // reverse EX
        if (mod_ex == 2) {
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
        int time = engine.statistics.time;

        // reverse EX
        if (mod_ex == 2) {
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

    private void addPermanentLine(GameEngine engine) {
        int time = engine.statistics.time;
        if (time >= next_permanent_line_delay && current_permanent_lines < fatigue_permanent_lines) {
            engine.field.addHurryupFloor(1, engine.getSkin());
            current_permanent_lines += 1;
            if (current_permanent_lines >= 8) {
                next_permanent_line_delay = time + 60;
            } else {
                next_permanent_line_delay = time + 30;
            }
            engine.playSE("garbage");
        }
    }

    private void setStartBgmlv(GameEngine engine) {
        bgmlv = 0;
    }

    private void setSpeed(GameEngine engine) {
        if (option_guideline) {
            engine.speed.are = 6;
            if (mod_ms == 2) {
                engine.speed.lineDelay = 45;
                engine.speed.areLine = 45;
            } else {
                engine.speed.lineDelay = 15;
                engine.speed.areLine = 15;
            }
            
        } else {
            engine.speed.are = 0;
            engine.speed.areLine = 0;
            if (mod_ms == 2) {
                engine.speed.lineDelay = 70;
            } else {
                engine.speed.lineDelay = 0;
            }
        }
    }

    private void updateGravity(GameEngine engine) {
        if (mod_gv == 2) {
            engine.speed.gravity = -1;
            engine.speed.lockDelay = GravRevLockDelay[current_floor];
        } else {
            float final_gv = (float)((0.02 + (0.0005 * (engine.statistics.time / 60.0))));
            if (mod_gv == 1) {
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
        drawMenu(engine, playerID, receiver, 0, EventReceiver.COLOR_BLUE, 0, 
            "GUIDELINE", GeneralUtil.getONorOFF(option_guideline),
            "EXPERT", returnModEnableStatus(mod_ex),
            "NO HOLD", returnModEnableStatus(mod_nh),
            "MESSINESS", returnModEnableStatus(mod_ms),
            "GRAVITY", returnModEnableStatus(mod_gv),
            "VOLATILITY", returnModEnableStatus(mod_vl),
            "DOUBLE HOLE", returnModEnableStatus(mod_dh),
            "INVISIBLE", returnModEnableStatus(mod_in),
            "ALL SPIN", returnModEnableStatus(mod_as),
            "DUO", "OFF"
        );
    }

    @Override 
    public boolean onSetting(GameEngine engine, int playerID) {
        if (engine.owner.replayMode == false) {
            int change = updateCursor(engine, 8, playerID);

            if (change != 0) {
                engine.playSE("change");

                switch (menuCursor) {
                   	case 0:
                        option_guideline = !option_guideline;
                        break;
                   	case 1:
                        mod_ex += change;
                        if (mod_ex < 0) mod_ex = 2;
                        if (mod_ex > 2) mod_ex = 0;
                        break;
                   	case 2:
                        mod_nh += change;
                        if (mod_nh < 0) mod_nh = 2;
                        if (mod_nh > 2) mod_nh = 0;
                        break;
                   	case 3:
                        mod_ms += change;
                        if (mod_ms < 0) mod_ms = 2;
                        if (mod_ms > 2) mod_ms = 0;
                        break;
                   	case 4:
                        mod_gv += change;
                        if (mod_gv < 0) mod_gv = 2;
                        if (mod_gv > 2) mod_gv = 0;
                        break;
                   	case 5:
                        mod_vl += change;
                        if (mod_vl < 0) mod_vl = 2;
                        if (mod_vl > 2) mod_vl = 0;
                        break;
                   	case 6:
                        mod_dh += change;
                        if (mod_dh < 0) mod_dh = 2;
                        if (mod_dh > 2) mod_dh = 0;
                        break;
                   	case 7:
                        mod_in += change;
                        if (mod_in < 0) mod_in = 2;
                        if (mod_in > 2) mod_in = 0;
                        break;
                   	case 8:
                        mod_as += change;
                        if (mod_as < 0) mod_as = 2;
                        if (mod_as > 2) mod_as = 0;
                        break;
                }
            }

            if (engine.ctrl.isPush(Controller.BUTTON_A) && (menuTime >= 5)) {
                engine.playSE("decide");
                saveSetting(owner.modeConfig);
                receiver.saveModeConfig(owner.modeConfig);
                owner.bgmStatus.bgm = current_floor - 1;
                menuTime = 0;
                return false;
            }

            if (engine.ctrl.isPush(Controller.BUTTON_B))  {
                engine.quitflag = true;
                menuTime = 0;
            }

            menuTime++;
        } else {
            menuTime++;
            menuCursor = -1;

            if (menuTime >= 60) {
                owner.bgmStatus.bgm = current_floor - 1;
                menuTime = 0;
                return false;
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
        lastHole = engine.random.nextInt(engine.field.getWidth());
        setSpeed(engine);
        if (mod_nh > 0) {
            engine.ruleopt.holdEnable = false;
        } else {
            engine.ruleopt.holdEnable = true;
        }
        if (mod_as == 2) {
            for (int i = 0; i < 10; i++) {
                // engine.field.addSingleHoleGarbage(engine.random.nextInt(engine.field.getWidth()), PLAYER_COLOR_BLOCK, engine.getSkin(), 1);
                recieveInstantAttack(engine, 1);
            }
        }
        if (mod_in > 0) {
            if (mod_in == 2) {
                engine.blockHidden = 30;
                engine.blockHiddenAnim = true;
                for (int i = 0; i < 3; i++) {
                    // engine.field.addSingleHoleGarbage(engine.random.nextInt(engine.field.getWidth()), PLAYER_COLOR_BLOCK, engine.getSkin(), 1);
                    recieveInstantAttack(engine, 1);
                }
            } else if (mod_in == 1) {
                engine.blockHidden = 300;
                engine.blockHiddenAnim = true;
            }
        }
        current_permanent_lines = 0;
        next_permanent_line_delay = 0;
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
            int time = engine.statistics.time;
            receiver.drawScoreFont(engine, playerID, 0, 3, "KO'S", EventReceiver.COLOR_BLUE);
            receiver.drawScoreFont(engine, playerID, 0, 4, String.valueOf(kos));
            
            receiver.drawScoreFont(engine, playerID, 0, 6, "PPS", EventReceiver.COLOR_BLUE);
            receiver.drawScoreFont(engine, playerID, 0, 7, String.format("%.2f", engine.statistics.pps));
            
            receiver.drawScoreFont(engine, playerID, 0, 9, "ATTACK", EventReceiver.COLOR_BLUE);
            receiver.drawScoreFont(engine, playerID, 0, 10, String.format("%d, %.2f/M", garbageSent, (float)(garbageSent * 3600) / (float)(time)));
            
            receiver.drawScoreFont(engine, playerID, 0, 12, "TIME", EventReceiver.COLOR_BLUE);
            receiver.drawScoreFont(engine, playerID, 0, 13, GeneralUtil.getTime(time));
            
            receiver.drawScoreFont(engine, playerID, 0, 15, "B2B", EventReceiver.COLOR_BLUE);
            int b2bcolor = (mod_as != 2) ? EventReceiver.COLOR_RED : EventReceiver.COLOR_PINK;
            if (b2b < 4) {
                b2bcolor = EventReceiver.COLOR_WHITE;
            } else if (b2b < 8) {
                b2bcolor = EventReceiver.COLOR_CYAN;
                if (mod_as == 2) {
                    b2bcolor = EventReceiver.COLOR_PURPLE;
                }
            } else if (b2b < 12) {
                b2bcolor = EventReceiver.COLOR_GREEN;
                if (mod_as == 2) {
                    b2bcolor = EventReceiver.COLOR_PURPLE;
                }
            } else if (b2b < 24) {
                b2bcolor = EventReceiver.COLOR_YELLOW;
                if (mod_as == 2) {
                    b2bcolor = EventReceiver.COLOR_PURPLE;
                }
            }
            receiver.drawScoreFont(engine, playerID, 0, 16, String.valueOf(b2b), b2bcolor);
            
            receiver.drawScoreFont(engine, playerID, 0, 18, "FLOOR", EventReceiver.COLOR_BLUE);
            receiver.drawScoreFont(engine, playerID, 6, 18, String.format("%d", current_floor));
            
            receiver.drawScoreFont(engine, playerID, 0, 19, "ALT", EventReceiver.COLOR_BLUE);
            receiver.drawScoreFont(engine, playerID, 4, 19, String.format("%.1f", altitude));
            

            String rank_str = String.format("%d %.1f/%d", speed_rank, speed_exp, 4 * speed_rank);
            receiver.drawScoreFont(engine, playerID, 0, 21, rank_str);

            if((lastEvent != EVENT_NONE)) { // && (scgettime < 120)
                String strPieceName = Piece.getPieceName(lastPiece);
            
                switch(lastEvent) {
                case EVENT_SINGLE:
                    receiver.drawMenuFont(engine, playerID, 2, 21, ((mod_as == 2) ? "VOID" : "SINGLE"), EventReceiver.COLOR_DARKBLUE);
                    break;
                case EVENT_DOUBLE:
                    receiver.drawMenuFont(engine, playerID, 2, 21, "DOUBLE", EventReceiver.COLOR_BLUE);
                    break;
                case EVENT_TRIPLE:
                    receiver.drawMenuFont(engine, playerID, 2, 21, "TRIPLE", EventReceiver.COLOR_GREEN);
                    break;
                case EVENT_FOUR:
                    if(b2b > 0) receiver.drawMenuFont(engine, playerID, 3, 21, "FOUR", EventReceiver.COLOR_RED);
                    else receiver.drawMenuFont(engine, playerID, 3, 21, "FOUR", EventReceiver.COLOR_ORANGE);
                    break;
                case EVENT_TSPIN_SINGLE_MINI:
                    if(b2b > 0) receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-MINI-S", EventReceiver.COLOR_RED);
                    else receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-MINI-S", EventReceiver.COLOR_ORANGE);
                    break;
                case EVENT_TSPIN_SINGLE:
                    if(b2b > 0) receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-SINGLE", EventReceiver.COLOR_RED);
                    else receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-SINGLE", EventReceiver.COLOR_ORANGE);
                    break;
                case EVENT_TSPIN_DOUBLE_MINI:
                    if(b2b > 0) receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-MINI-D", EventReceiver.COLOR_RED);
                    else receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-MINI-D", EventReceiver.COLOR_ORANGE);
                    break;
                case EVENT_TSPIN_DOUBLE:
                    if(b2b > 0) receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-DOUBLE", EventReceiver.COLOR_RED);
                    else receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-DOUBLE", EventReceiver.COLOR_ORANGE);
                    break;
                case EVENT_TSPIN_TRIPLE:
                    if(b2b > 0) receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-TRIPLE", EventReceiver.COLOR_RED);
                    else receiver.drawMenuFont(engine, playerID, 1, 21, strPieceName + "-TRIPLE", EventReceiver.COLOR_ORANGE);
                    break;
                case EVENT_TSPIN_EZ:
                    if(b2b > 0) receiver.drawMenuFont(engine, playerID, 3, 21, "EZ-" + strPieceName, EventReceiver.COLOR_RED);
                    else receiver.drawMenuFont(engine, playerID, 3, 21, "EZ-" + strPieceName, EventReceiver.COLOR_ORANGE);
                    break;
                }
            
                if (lastCombo >= 2) {
                    receiver.drawMenuFont(engine, playerID, 2, 22, (lastCombo - 1) + "COMBO", EventReceiver.COLOR_CYAN);
                }
            }
            if (garbage > 0) {
                int x = receiver.getFieldDisplayPositionX(engine, playerID);
                int y = receiver.getFieldDisplayPositionY(engine, playerID);
                int fontColor = EventReceiver.COLOR_WHITE;

                if (garbage >= 1) fontColor = EventReceiver.COLOR_YELLOW;
                if (garbage >= 3) fontColor = EventReceiver.COLOR_ORANGE;
                if (garbage >= 4) fontColor = EventReceiver.COLOR_RED;

                String strTempGarbage = String.format("%5d", garbage);
                receiver.drawDirectFont(engine, playerID, x + 96, y + 372, strTempGarbage, fontColor);
            }

            renderFatigueText(engine, playerID);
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

    @Override
    public void onLast(GameEngine engine, int playerID) {
        int time = engine.statistics.time; // Note: game running on 60hz
        int rank = speed_rank;
        float height0 = altitude;

        if (game_started) {
            if (time >= speed_rank_locked_until) {
                int leakSpeed = 3;
                if (mod_ex > 0) {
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
                speed_exp -= nextRankXP;
                last_rank_change_was_promote = true;
                speed_rank_locked_until = time + Math.max(60, 60 * (5 - promotion_fatigue));
                promotion_fatigue++;
                rank++;
                engine.playSE("cool");
            }
    
            if (last_rank_change_was_promote && speed_exp >= 2 * (rank - 1)) {
                promotion_fatigue = 0;
            }
    
            speed_rank = (int)(rank + speed_exp / (4 * rank));
            if (hyperspeed) {
                if (speed_rank <= 6) {
                    hyperspeed = false;
                }
            } else {
                if (speed_rank >= SpeedrunReq[current_floor] && SpeedrunReq[current_floor] > 0) {
                    hyperspeed = true;
                }
            }
    
            float o = altitude;
            int floor = getFloorLevel(engine, o);
    
            if (mod_ex == 2) {
                altitude = Math.max(tableFloors[floor - 1], (float)(o - 0.05 * (floor * floor + floor + 10) / 60));
            } else {
                altitude += 0.25 * rank / 60 * getSpeedCap(engine, o);
            }
    
            if (altitude_bonus > 0) {
                if (altitude_bonus <= 0.05) {
                    altitude += altitude_bonus;
                    altitude_bonus = 0;
                } else {
                    float delta = Math.min(10, (float)(0.1 * altitude_bonus));
                    altitude += delta;
                    altitude_bonus -= delta;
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
                engine.framecolor = GameEngine.FRAME_COLOR_YELLOW;
            } else {
                owner.bgmStatus.bgm = current_floor - 1;
                engine.framecolor = GameEngine.FRAME_COLOR_BLUE;
            }

            // Garbage related
            setGarbageMesiness(engine);
            if (garbage_rising_amount > 0) {
                garbage_inteval = Math.max(0, --garbage_inteval);
                if (garbage_inteval <= 0) {
                    if (getTotalAmount(engine) <= 0) {
                        garbage_rising_amount = 0;
                    } else {
                        garbagerising(engine, 1);
                        garbage_rising_amount--;
                    }
                    garbage_inteval = 6;
                }
            }

            // Fatigue
            setTimeFatigue(engine);
            addPermanentLine(engine);
        }
        
        updateGravity(engine);
        garbage = getTotalAmount(engine);
    }

    @Override 
    public void calcScore(GameEngine engine, int playerID, int lines) {
        boolean current_tspin = engine.tspin;
        // Attack
        if (lines > 0) {
            as_last_spin_zero = false;
            int pts = 0;

            if (engine.tspin) {
                if(engine.tspinez) {
                    lastEvent = EVENT_TSPIN_EZ;
                } else if (lines == 1) {
                    if (engine.tspinmini) {
                        lastEvent = EVENT_TSPIN_SINGLE_MINI;
                    } else {
                        pts += 2;
                        lastEvent = EVENT_TSPIN_SINGLE;
                    }
                } else if (lines == 2) {
                    if (engine.tspinmini) {
                        lastEvent = EVENT_TSPIN_DOUBLE_MINI;
                    } else {
                        pts += 4;
                        lastEvent = EVENT_TSPIN_DOUBLE;
                    }
                } else if (lines == 3) {
                    if (engine.tspinmini) {
                        lastEvent = EVENT_TSPIN_TRIPLE_MINI;
                    } else {
                        pts += 6;
                        lastEvent = EVENT_TSPIN_TRIPLE;
                    }
                }
            } else {
                int original_lines = lines;
                if (mod_as == 2) {
                    lines = 1;
                }
                if (lines == 1) {
                    if (mod_ex == 0 && (engine.combo - 1 <= 0)) {
                        pts += 1;
                    }
                    lastEvent = EVENT_SINGLE;
                } else if (lines == 2) {
                    pts += 1;
                    lastEvent = EVENT_DOUBLE;
                } else if (lines == 3) {
                    pts += 2;
                    lastEvent = EVENT_TRIPLE;
                } else if (lines == 4) {
                    pts += 4;
                    lastEvent = EVENT_FOUR;
                }
            }

            // B2B
            if (engine.b2b) {
                b2b += 1;
                pts += 1;
            } else {
                int b2b_surge = b2b;
                if (b2b < 4) {
                    b2b_surge = 0;
                } else if (mod_as != 2) {
                    b2b_surge = Math.max(0, b2b_surge - 3);
                }
                pts += b2b_surge;
                b2b = 0;
            }

            // Combo
            if (engine.comboType != GameEngine.COMBO_TYPE_DISABLE) {
                int cmbindex = engine.combo - 1;
                if (cmbindex < 0) cmbindex = 0;
                if (cmbindex >= COMBO_ATTACK_TABLE.length) cmbindex = COMBO_ATTACK_TABLE.length - 1;
                pts += COMBO_ATTACK_TABLE[cmbindex];
                lastCombo = engine.combo;
            }

            // All Clear
            if ((lines >= 1) && (engine.field.isEmpty())) {
                engine.playSE("bravo");
                pts += 3;
                b2b += 1;
            }

            // Attack lines count
            garbageSent += pts;
            lastPiece = engine.nowPieceObject.id;

            // Cancelling
            int original_attack = pts;
            int cancelled = 0;
            if (mod_dh != 2 && garbage > 0) {
                cancelled = garbagecancel(engine, pts);
                pts = original_attack - cancelled;
            }

            if (pts > 0) {
                sendAttack(engine, pts);
            }

            if (cancelled > 0 && mod_ex == 0) {
                speed_exp += cancelled + 0.05;
            }

            if (mod_ex == 0) {
                speed_exp += Math.min(lines, 2) + 0.05;
            }
        } 

        if (lines <= 0) {
            if (engine.tspin) {
                
                if (mod_as != 0) {
                    lastEvent = EVENT_TSPIN_ZERO;
                    if (current_tspin == as_last_spin_zero) {
                        switch (mod_as) {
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
                    as_last_spin_zero = true;
                    as_previous_action = EVENT_TSPIN_ZERO;
                }
            }
            
            if (garbage > 0) {
                if (mod_ex != 0) {
                    garbagerising(engine, 8);
                } else {
                    garbage_rising_amount = Math.min(garbage_rising_amount + 8, getTotalAmount(engine));
                }
            }
            if (mod_as == 0) {
                lastEvent = EVENT_NONE;
            }
        }

        if (mod_as != 0 && lastEvent != EVENT_NONE) {
            int clear_piece = lastPiece;
            switch (mod_as) {
                case 1:
                    if (lines > 0) {
                        if (as_previous_action == lastEvent) {
                            if (engine.tspin) {
                                if (clear_piece == as_previous_action_piece) {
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
                        if (as_previous_action == lastEvent) {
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
            as_previous_action = lastEvent;
            as_previous_action_piece = lastPiece;
        }
    }

    @Override
    public boolean onGameOver(GameEngine engine, int playerID) {
        game_started = false;
        return false;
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
