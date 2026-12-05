package dev.zyronix.autoweb;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

public final class AutoWebClient implements ClientModInitializer {
    private static KeyMapping menuKey;
    private static KeyMapping hitWebToggle;
    private static KeyMapping plateWebToggle;
    private static KeyMapping triggerBotToggle;
    private static KeyMapping shieldBreakerToggle;

    public static void syncKeyMappings() {
        if (hitWebToggle != null) hitWebToggle.setKey(InputConstants.Type.KEYSYM.getOrCreate(AutoWebConfig.toggleKey));
        if (plateWebToggle != null) plateWebToggle.setKey(InputConstants.Type.KEYSYM.getOrCreate(MoleFightConfig.toggleKey));
        if (triggerBotToggle != null) triggerBotToggle.setKey(InputConstants.Type.KEYSYM.getOrCreate(TriggerBotConfig.toggleKey));
        if (shieldBreakerToggle != null) shieldBreakerToggle.setKey(InputConstants.Type.KEYSYM.getOrCreate(ShieldBreakerConfig.toggleKey));
        KeyMapping.resetMapping();
    }

    @Override
    public void onInitializeClient() {
        AutoWebConfig.load();
        MoleFightConfig.load();
        TriggerBotConfig.load();
        ShieldBreakerConfig.load();
        AutoWebEngine.register();
        MoleFightEngine.register();
        // Legacy TriggerBot and ShieldBreaker classes remain in source for compatibility,
        // but MOLEFIGHT's active client now exposes only the two web modules.
        menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hitweb.menu", InputConstants.Type.KEYSYM, InputConstants.KEY_F4, KeyMapping.Category.MISC));
        hitWebToggle = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hitweb.toggle", InputConstants.Type.KEYSYM, AutoWebConfig.toggleKey, KeyMapping.Category.MISC));
        plateWebToggle = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.molefight.toggle", InputConstants.Type.KEYSYM, MoleFightConfig.toggleKey, KeyMapping.Category.MISC));
        triggerBotToggle = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.molefight.triggerbot", InputConstants.Type.KEYSYM, TriggerBotConfig.toggleKey, KeyMapping.Category.MISC));
        shieldBreakerToggle = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.molefight.shieldbreaker", InputConstants.Type.KEYSYM, ShieldBreakerConfig.toggleKey, KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) client.gui.setScreen(client.gui.screen() instanceof MoleFightScreen ? null : new MoleFightScreen());
            while (hitWebToggle.consumeClick()) { AutoWebConfig.enabled = !AutoWebConfig.enabled; AutoWebConfig.save(); }
            while (plateWebToggle.consumeClick()) { MoleFightConfig.enabled = !MoleFightConfig.enabled; MoleFightConfig.save(); }
            while (triggerBotToggle.consumeClick()) { TriggerBotConfig.enabled = !TriggerBotConfig.enabled; TriggerBotConfig.save(); }
            while (shieldBreakerToggle.consumeClick()) { ShieldBreakerConfig.enabled = !ShieldBreakerConfig.enabled; ShieldBreakerConfig.save(); }
        });
        System.out.println("[HitWeb] Loaded. F4 opens the module menu.");
    }

    private static final class HitWebScreen extends Screen {
        private String page = "home";
        private Button first, second, enabled, setting1, setting2, setting3, back;
        private String captureTarget = null;

        HitWebScreen() { super(Component.literal("Hit Web")); }

        @Override protected void init() {
            clearWidgets();
            int x=width/2-125, y=height/2-48;
            if (page.equals("home")) {
                first=addRenderableWidget(Button.builder(Component.literal("✦  HIT WEB  ›"), b->{page="hit";init();}).bounds(x,y,250,34).build());
                second=addRenderableWidget(Button.builder(Component.literal("✦  PRESSURE PLATE HIT WEB  ›"), b->{page="plate";init();}).bounds(x,y+44,250,34).build());
                addRenderableWidget(Button.builder(Component.literal("✦  MOLEFIGHT TRIGGERBOT  ›"), b->{page="trigger";init();}).bounds(x,y+88,250,34).build());
                addRenderableWidget(Button.builder(Component.literal("✦  INSTANT SHIELD BREAKER  ›"), b->{page="shield";init();}).bounds(x,y+132,250,34).build());
                addRenderableWidget(Button.builder(Component.literal("CLOSE"), b->onClose()).bounds(x,y+176,250,22).build());
            } else if (page.equals("hit")) {
                enabled=addRenderableWidget(Button.builder(hitEnabled(),b->{AutoWebConfig.enabled=!AutoWebConfig.enabled;AutoWebConfig.save();enabled.setMessage(hitEnabled());}).bounds(x,y,250,22).build());
                setting1=addRenderableWidget(Button.builder(Component.literal("Placement: "+AutoWebConfig.placement),b->{AutoWebConfig.placement=AutoWebConfig.placement==AutoWebConfig.Placement.FEET?AutoWebConfig.Placement.HEAD:AutoWebConfig.Placement.FEET;AutoWebConfig.save();setting1.setMessage(Component.literal("Placement: "+AutoWebConfig.placement));}).bounds(x,y+25,250,22).build());
                setting2=addRenderableWidget(Button.builder(Component.literal("Delay: "+AutoWebConfig.delayTicks+" ticks"),b->{AutoWebConfig.delayTicks=(AutoWebConfig.delayTicks+1)%4;AutoWebConfig.save();setting2.setMessage(Component.literal("Delay: "+AutoWebConfig.delayTicks+" ticks"));}).bounds(x,y+50,250,22).build());
                setting3=addRenderableWidget(Button.builder(Component.literal("Range: "+AutoWebConfig.range+" blocks"),b->{AutoWebConfig.range=AutoWebConfig.range>=6?2:AutoWebConfig.range+1;AutoWebConfig.save();setting3.setMessage(Component.literal("Range: "+AutoWebConfig.range+" blocks"));}).bounds(x,y+75,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Visible Aim: "+AutoWebConfig.visibleAim),b->{AutoWebConfig.visibleAim=!AutoWebConfig.visibleAim;AutoWebConfig.save();b.setMessage(Component.literal("Visible Aim: "+AutoWebConfig.visibleAim));}).bounds(x,y+100,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Rotation Speed: "+AutoWebConfig.rotationSpeed),b->{AutoWebConfig.rotationSpeed=AutoWebConfig.rotationSpeed>=60?5:AutoWebConfig.rotationSpeed+5;AutoWebConfig.save();b.setMessage(Component.literal("Rotation Speed: "+AutoWebConfig.rotationSpeed));}).bounds(x,y+125,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Smooth Rotation: "+AutoWebConfig.smoothRotation),b->{AutoWebConfig.smoothRotation=!AutoWebConfig.smoothRotation;AutoWebConfig.save();b.setMessage(Component.literal("Smooth Rotation: "+AutoWebConfig.smoothRotation));}).bounds(x,y+150,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Restore Previous View: "+AutoWebConfig.restorePreviousView),b->{AutoWebConfig.restorePreviousView=!AutoWebConfig.restorePreviousView;AutoWebConfig.save();b.setMessage(Component.literal("Restore Previous View: "+AutoWebConfig.restorePreviousView));}).bounds(x,y+175,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("TOGGLE KEY: "+AutoWebConfig.toggleKey+" [bind]"),b->{captureTarget="hit";b.setMessage(Component.literal("PRESS ANY KEY"));}).bounds(x,y+200,250,22).build());
                back=addRenderableWidget(Button.builder(Component.literal("BACK"),b->{page="home";init();}).bounds(x,y+225,250,22).build());
            } else if (page.equals("trigger")) {
                enabled=addRenderableWidget(Button.builder(Component.literal("TRIGGERBOT: "+(TriggerBotConfig.enabled?"ON":"OFF")),b->{TriggerBotConfig.enabled=!TriggerBotConfig.enabled;TriggerBotConfig.save();b.setMessage(Component.literal("TRIGGERBOT: "+(TriggerBotConfig.enabled?"ON":"OFF")));}).bounds(x,y,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Mode: "+TriggerBotConfig.mode),b->{TriggerBotConfig.mode=TriggerBotConfig.Mode.values()[(TriggerBotConfig.mode.ordinal()+1)%3];TriggerBotConfig.save();b.setMessage(Component.literal("Mode: "+TriggerBotConfig.mode));}).bounds(x,y+25,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Critical Priority: "+TriggerBotConfig.criticalPriority),b->{TriggerBotConfig.criticalPriority=!TriggerBotConfig.criticalPriority;TriggerBotConfig.save();b.setMessage(Component.literal("Critical Priority: "+TriggerBotConfig.criticalPriority));}).bounds(x,y+50,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Combo Optimization: "+TriggerBotConfig.comboOptimization),b->{TriggerBotConfig.comboOptimization=!TriggerBotConfig.comboOptimization;TriggerBotConfig.save();b.setMessage(Component.literal("Combo Optimization: "+TriggerBotConfig.comboOptimization));}).bounds(x,y+75,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Auto Jump: "+TriggerBotConfig.autoJump),b->{TriggerBotConfig.autoJump=!TriggerBotConfig.autoJump;TriggerBotConfig.save();b.setMessage(Component.literal("Auto Jump: "+TriggerBotConfig.autoJump));}).bounds(x,y+100,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Range: "+TriggerBotConfig.range+" blocks"),b->{TriggerBotConfig.range=TriggerBotConfig.range>=6?2:TriggerBotConfig.range+0.5f;TriggerBotConfig.save();b.setMessage(Component.literal("Range: "+TriggerBotConfig.range+" blocks"));}).bounds(x,y+125,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Attack Cooldown: "+TriggerBotConfig.attackCooldownPercent+"%"),b->{TriggerBotConfig.attackCooldownPercent=TriggerBotConfig.attackCooldownPercent>=100?50:TriggerBotConfig.attackCooldownPercent+10;TriggerBotConfig.save();b.setMessage(Component.literal("Attack Cooldown: "+TriggerBotConfig.attackCooldownPercent+"%"));}).bounds(x,y+150,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Critical Cooldown: "+TriggerBotConfig.criticalCooldownPercent+"%"),b->{TriggerBotConfig.criticalCooldownPercent=TriggerBotConfig.criticalCooldownPercent>=100?50:TriggerBotConfig.criticalCooldownPercent+10;TriggerBotConfig.save();b.setMessage(Component.literal("Critical Cooldown: "+TriggerBotConfig.criticalCooldownPercent+"%"));}).bounds(x,y+175,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("TOGGLE KEY: "+TriggerBotConfig.toggleKey+" [bind]"),b->{captureTarget="trigger";b.setMessage(Component.literal("PRESS ANY KEY"));}).bounds(x,y+200,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Pause While Eating: "+TriggerBotConfig.pauseWhileEating),b->{TriggerBotConfig.pauseWhileEating=!TriggerBotConfig.pauseWhileEating;TriggerBotConfig.save();b.setMessage(Component.literal("Pause While Eating: "+TriggerBotConfig.pauseWhileEating));}).bounds(x,y+225,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Pause While Drinking: "+TriggerBotConfig.pauseWhileDrinking),b->{TriggerBotConfig.pauseWhileDrinking=!TriggerBotConfig.pauseWhileDrinking;TriggerBotConfig.save();b.setMessage(Component.literal("Pause While Drinking: "+TriggerBotConfig.pauseWhileDrinking));}).bounds(x,y+250,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Pause While Using Shield: "+TriggerBotConfig.pauseWhileUsingShield),b->{TriggerBotConfig.pauseWhileUsingShield=!TriggerBotConfig.pauseWhileUsingShield;TriggerBotConfig.save();b.setMessage(Component.literal("Pause While Using Shield: "+TriggerBotConfig.pauseWhileUsingShield));}).bounds(x,y+275,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Pause While Charging: "+TriggerBotConfig.pauseWhileChargingWeapons),b->{TriggerBotConfig.pauseWhileChargingWeapons=!TriggerBotConfig.pauseWhileChargingWeapons;TriggerBotConfig.save();b.setMessage(Component.literal("Pause While Charging: "+TriggerBotConfig.pauseWhileChargingWeapons));}).bounds(x,y+300,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Pause During Item Use: "+TriggerBotConfig.pauseDuringItemUse),b->{TriggerBotConfig.pauseDuringItemUse=!TriggerBotConfig.pauseDuringItemUse;TriggerBotConfig.save();b.setMessage(Component.literal("Pause During Item Use: "+TriggerBotConfig.pauseDuringItemUse));}).bounds(x,y+325,250,22).build());
                back=addRenderableWidget(Button.builder(Component.literal("BACK"),b->{page="home";init();}).bounds(x,y+350,250,22).build());
            } else if (page.equals("shield")) {
                int sy=height/2-145;
                enabled=addRenderableWidget(Button.builder(Component.literal("SHIELD BREAKER: "+(ShieldBreakerConfig.enabled?"ON":"OFF")),b->{ShieldBreakerConfig.enabled=!ShieldBreakerConfig.enabled;ShieldBreakerConfig.save();b.setMessage(Component.literal("SHIELD BREAKER: "+(ShieldBreakerConfig.enabled?"ON":"OFF")));}).bounds(x,sy,250,21).build());
                addRenderableWidget(Button.builder(Component.literal("Instant Detection: "+ShieldBreakerConfig.instantDetection),b->{ShieldBreakerConfig.instantDetection=!ShieldBreakerConfig.instantDetection;ShieldBreakerConfig.save();b.setMessage(Component.literal("Instant Detection: "+ShieldBreakerConfig.instantDetection));}).bounds(x,sy+23,250,21).build());
                addRenderableWidget(Button.builder(Component.literal("Flick Detection: "+ShieldBreakerConfig.flickDetection),b->{ShieldBreakerConfig.flickDetection=!ShieldBreakerConfig.flickDetection;ShieldBreakerConfig.save();b.setMessage(Component.literal("Flick Detection: "+ShieldBreakerConfig.flickDetection));}).bounds(x,sy+46,250,21).build());
                addRenderableWidget(Button.builder(Component.literal("Auto Axe Switch: "+ShieldBreakerConfig.autoAxeSwitch),b->{ShieldBreakerConfig.autoAxeSwitch=!ShieldBreakerConfig.autoAxeSwitch;ShieldBreakerConfig.save();b.setMessage(Component.literal("Auto Axe Switch: "+ShieldBreakerConfig.autoAxeSwitch));}).bounds(x,sy+69,250,21).build());
                addRenderableWidget(Button.builder(Component.literal("Visible Slot Switching: "+ShieldBreakerConfig.visibleSlotSwitching),b->{ShieldBreakerConfig.visibleSlotSwitching=!ShieldBreakerConfig.visibleSlotSwitching;ShieldBreakerConfig.save();b.setMessage(Component.literal("Visible Slot Switching: "+ShieldBreakerConfig.visibleSlotSwitching));}).bounds(x,sy+92,250,21).build());
                addRenderableWidget(Button.builder(Component.literal("Auto Attack: "+ShieldBreakerConfig.autoAttack),b->{ShieldBreakerConfig.autoAttack=!ShieldBreakerConfig.autoAttack;ShieldBreakerConfig.save();b.setMessage(Component.literal("Auto Attack: "+ShieldBreakerConfig.autoAttack));}).bounds(x,sy+115,250,21).build());
                addRenderableWidget(Button.builder(Component.literal("Target Range: "+ShieldBreakerConfig.targetRange+" blocks"),b->{ShieldBreakerConfig.targetRange=ShieldBreakerConfig.targetRange>=6?2:Math.min(6,ShieldBreakerConfig.targetRange+0.5f);ShieldBreakerConfig.save();b.setMessage(Component.literal("Target Range: "+ShieldBreakerConfig.targetRange+" blocks"));}).bounds(x,sy+138,250,21).build());
                addRenderableWidget(Button.builder(Component.literal("Detection Sensitivity: "+ShieldBreakerConfig.sensitivity),b->{ShieldBreakerConfig.sensitivity=ShieldBreakerConfig.sensitivity>=10?1:ShieldBreakerConfig.sensitivity+1;ShieldBreakerConfig.save();b.setMessage(Component.literal("Detection Sensitivity: "+ShieldBreakerConfig.sensitivity));}).bounds(x,sy+161,250,21).build());
                addRenderableWidget(Button.builder(Component.literal("Restore Previous Weapon: "+ShieldBreakerConfig.restorePreviousWeapon),b->{ShieldBreakerConfig.restorePreviousWeapon=!ShieldBreakerConfig.restorePreviousWeapon;ShieldBreakerConfig.save();b.setMessage(Component.literal("Restore Previous Weapon: "+ShieldBreakerConfig.restorePreviousWeapon));}).bounds(x,sy+184,250,21).build());
                addRenderableWidget(Button.builder(Component.literal("Break Confirmation: "+ShieldBreakerConfig.breakConfirmation),b->{ShieldBreakerConfig.breakConfirmation=!ShieldBreakerConfig.breakConfirmation;ShieldBreakerConfig.save();b.setMessage(Component.literal("Break Confirmation: "+ShieldBreakerConfig.breakConfirmation));}).bounds(x,sy+207,250,21).build());
                addRenderableWidget(Button.builder(Component.literal("Notifications: "+ShieldBreakerConfig.notifications),b->{ShieldBreakerConfig.notifications=!ShieldBreakerConfig.notifications;ShieldBreakerConfig.save();b.setMessage(Component.literal("Notifications: "+ShieldBreakerConfig.notifications));}).bounds(x,sy+230,250,21).build());
                addRenderableWidget(Button.builder(Component.literal("TOGGLE KEY: "+ShieldBreakerConfig.toggleKey+" [bind]"),b->{captureTarget="shield";b.setMessage(Component.literal("PRESS ANY KEY"));}).bounds(x,sy+253,250,21).build());
                back=addRenderableWidget(Button.builder(Component.literal("BACK"),b->{page="home";init();}).bounds(x,sy+276,250,21).build());
            } else {
                enabled=addRenderableWidget(Button.builder(plateEnabled(),b->{MoleFightConfig.enabled=!MoleFightConfig.enabled;MoleFightConfig.save();enabled.setMessage(plateEnabled());}).bounds(x,y,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Visible Aim: "+MoleFightConfig.visibleAim),b->{MoleFightConfig.visibleAim=!MoleFightConfig.visibleAim;MoleFightConfig.save();b.setMessage(Component.literal("Visible Aim: "+MoleFightConfig.visibleAim));}).bounds(x,y+25,250,22).build());
                setting1=addRenderableWidget(Button.builder(Component.literal("Rotation Speed: "+MoleFightConfig.rotationSpeed),b->{MoleFightConfig.rotationSpeed=MoleFightConfig.rotationSpeed>=60?5:MoleFightConfig.rotationSpeed+5;MoleFightConfig.save();setting1.setMessage(Component.literal("Rotation Speed: "+MoleFightConfig.rotationSpeed));}).bounds(x,y+50,250,22).build());
                setting2=addRenderableWidget(Button.builder(Component.literal("Prediction: "+MoleFightConfig.predictionMs+" ms"),b->{MoleFightConfig.predictionMs=MoleFightConfig.predictionMs>=500?0:MoleFightConfig.predictionMs+50;MoleFightConfig.save();setting2.setMessage(Component.literal("Prediction: "+MoleFightConfig.predictionMs+" ms"));}).bounds(x,y+75,250,22).build());
                setting3=addRenderableWidget(Button.builder(Component.literal("Placement Delay: "+MoleFightConfig.placementDelay+" ticks"),b->{MoleFightConfig.placementDelay=(MoleFightConfig.placementDelay+1)%6;MoleFightConfig.save();setting3.setMessage(Component.literal("Placement Delay: "+MoleFightConfig.placementDelay+" ticks"));}).bounds(x,y+100,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Restore Original Slot: "+MoleFightConfig.restoreSlot),b->{MoleFightConfig.restoreSlot=!MoleFightConfig.restoreSlot;MoleFightConfig.save();b.setMessage(Component.literal("Restore Original Slot: "+MoleFightConfig.restoreSlot));}).bounds(x,y+125,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Smooth Rotation: "+MoleFightConfig.smoothRotation),b->{MoleFightConfig.smoothRotation=!MoleFightConfig.smoothRotation;MoleFightConfig.save();b.setMessage(Component.literal("Smooth Rotation: "+MoleFightConfig.smoothRotation));}).bounds(x,y+150,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("Restore Previous View: "+MoleFightConfig.restorePreviousView),b->{MoleFightConfig.restorePreviousView=!MoleFightConfig.restorePreviousView;MoleFightConfig.save();b.setMessage(Component.literal("Restore Previous View: "+MoleFightConfig.restorePreviousView));}).bounds(x,y+175,250,22).build());
                addRenderableWidget(Button.builder(Component.literal("TOGGLE KEY: "+MoleFightConfig.toggleKey+" [bind]"),b->{captureTarget="plate";b.setMessage(Component.literal("PRESS ANY KEY"));}).bounds(x,y+200,250,22).build());
                back=addRenderableWidget(Button.builder(Component.literal("BACK"),b->{page="home";init();}).bounds(x,y+225,250,22).build());
            }
        }
        private void bindKey(int key) {
            if ("hit".equals(captureTarget)) { AutoWebConfig.toggleKey=key; hitWebToggle.setKey(InputConstants.Type.KEYSYM.getOrCreate(key)); AutoWebConfig.save(); }
            else if ("plate".equals(captureTarget)) { MoleFightConfig.toggleKey=key; plateWebToggle.setKey(InputConstants.Type.KEYSYM.getOrCreate(key)); MoleFightConfig.save(); }
            else if ("trigger".equals(captureTarget)) { TriggerBotConfig.toggleKey=key; triggerBotToggle.setKey(InputConstants.Type.KEYSYM.getOrCreate(key)); TriggerBotConfig.save(); }
            else if ("shield".equals(captureTarget)) { ShieldBreakerConfig.toggleKey=key; shieldBreakerToggle.setKey(InputConstants.Type.KEYSYM.getOrCreate(key)); ShieldBreakerConfig.save(); }
            KeyMapping.resetMapping(); captureTarget=null; init();
        }
        private static Component hitEnabled(){return Component.literal("HIT WEB: "+(AutoWebConfig.enabled?"ON":"OFF")+"  [key "+AutoWebConfig.toggleKey+"]");}
        private static Component plateEnabled(){return Component.literal("PLATE HIT WEB: "+(MoleFightConfig.enabled?"ON":"OFF")+"  [key "+MoleFightConfig.toggleKey+"]");}

        @Override public boolean keyPressed(KeyEvent event) {
            if (captureTarget != null) {
                int key=event.key();
                if (key==InputConstants.KEY_ESCAPE) { captureTarget=null; init(); return true; }
                if (key==InputConstants.KEY_BACKSPACE || key==InputConstants.KEY_DELETE) { bindKey(-1); return true; }
                if (key>=0) { bindKey(key); return true; }
            }
            return super.keyPressed(event);
        }
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float pt) {
            g.fill(0,0,width,height,0xE9000000);
            g.fill(width/2-145,height/2-(page.equals("home")?165:200),width/2+145,height/2+(page.equals("home")?160:page.equals("plate")?165:page.equals("trigger")?355:page.equals("shield")?330:150),0xFF101014);
            g.fill(width/2-145,height/2-(page.equals("home")?95:page.equals("plate")?165:150),width/2+145,height/2-(page.equals("home")?162:197),0xFF8B5CF6);
            super.extractRenderState(g,mx,my,pt);
            String heading=page.equals("home")?"MOLEFIGHT CLIENT":page.equals("hit")?"HIT WEB CONFIG":page.equals("plate")?"PRESSURE PLATE HIT WEB":page.equals("shield")?"INSTANT SHIELD BREAKER":"HYBRID TRIGGERBOT";
            g.text(font,heading,width/2-font.width(heading)/2,height/2-(page.equals("home")?-151:186),0xFFFFFFFF,true);
            if(page.equals("home")) g.text(font,"Choose a module • Right-click to configure",width/2-112,height/2+195,0xFFAAAAAA,false);
        }
        @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            double mx=event.x(), my=event.y();
            if(page.equals("home") && event.button()==1) {
                int x=width/2-125;
                if(mx>=x&&mx<=x+250) {
                    if(my>=height/2-48&&my<=height/2-18){page="hit";init();return true;}
                    if(my>=height/2-8&&my<=height/2+22){page="plate";init();return true;} if(my>=height/2+36&&my<=height/2+70){page="trigger";init();return true;} if(my>=height/2+84&&my<=height/2+118){page="shield";init();return true;}
                }
            }
            if(event.button()==1 && !page.equals("home")) { double x=width/2-125, y=page.equals("shield")?height/2-145:height/2-48; double keyY=page.equals("shield")?y+253:y+200; if(mx>=x&&mx<=x+250&&my>=keyY&&my<=keyY+23) { captureTarget=page.equals("hit")?"hit":page.equals("plate")?"plate":page.equals("shield")?"shield":"trigger"; return true; } }
            return super.mouseClicked(event,doubleClick);
        }
        @Override public void onClose(){minecraft.gui.setScreen(null);}
        @Override public boolean isPauseScreen(){return false;}
    }
}
