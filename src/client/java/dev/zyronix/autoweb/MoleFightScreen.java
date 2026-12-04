package dev.zyronix.autoweb;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Custom MOLEFIGHT black/purple dashboard. All controls write to the existing configs. */
public final class MoleFightScreen extends Screen {
    private static final int BG=0xF008090D, PANEL=0xFF11131A, CARD=0xFF191C26, LINE=0xFF303443;
    private static final int PURPLE=0xFF9B72FF, BLUE=0xFF62BFFF, WHITE=0xFFF4F2FA, MUTED=0xFF9297A8;
    private String page="dashboard", module="", capture=null;
    private int scroll=0;
    public MoleFightScreen(){super(Component.literal("MOLEFIGHT"));}
    @Override public boolean isPauseScreen(){return false;}

    private int left(){return Math.max(8,width/2-Math.min(380,width/2-8));}
    private int right(){return Math.min(width-8,width/2+Math.min(380,width/2-8));}
    private int top(){return Math.max(8,height/2-Math.min(225,height/2-8));}
    private int bottom(){return Math.min(height-8,height/2+Math.min(225,height/2-8));}
    private int side(){return Math.min(136,(right()-left())/3);}
    private int x(){return left()+side()+16;}
    private int w(){return right()-x()-16;}

    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float pt){
        g.fill(0,0,width,height,BG); g.fill(left(),top(),right(),bottom(),PANEL);
        g.fill(left(),top(),left()+3,bottom(),PURPLE); g.fill(left()+3,top(),left()+side(),bottom(),0xFF0D0F15);
        g.text(font,"M",left()+15,top()+16,PURPLE,true); g.text(font,"MOLEFIGHT",left()+35,top()+16,WHITE,true);
        g.text(font,"PREMIUM CLIENT",left()+15,top()+33,MUTED,false);
        nav(g,"DASHBOARD",top()+66,page.equals("dashboard"));
        nav(g,"MODULES",top()+96,page.equals("dashboard"));
        nav(g,"SETTINGS",top()+126,page.equals("settings"));
        g.fill(left()+12,bottom()-42,left()+side()-12,bottom()-41,LINE);
        g.text(font,"FABRIC  •  26.2",left()+15,bottom()-29,MUTED,false);
        if(page.equals("dashboard")) dashboard(g); else if(page.equals("settings")) settings(g); else config(g);
        if(capture!=null){
            int bx=width/2-105,by=height/2-25; g.fill(bx,by,bx+210,by+50,0xFF252336);
            g.fill(bx,by,bx+210,by+2,BLUE); center(g,"PRESS ANY KEY",width/2,by+12,WHITE);
            center(g,"ESC  •  CANCEL",width/2,by+30,MUTED);
        }
    }
    private void nav(GuiGraphicsExtractor g,String s,int y,boolean active){
        g.fill(left()+9,y-6,left()+side()-8,y+17,active?0xFF29223B:0x00000000);
        if(active)g.fill(left()+9,y-6,left()+11,y+17,PURPLE);
        g.text(font,s,left()+18,y,active?WHITE:MUTED,active);
    }
    private void dashboard(GuiGraphicsExtractor g){
        g.text(font,"Combat modules",x(),top()+18,WHITE,true);
        g.text(font,"Right-click a card or press CONFIG to edit its settings.",x(),top()+35,MUTED,false);
        String[] ids={"trigger","shield","plate","web"};
        String[] names={"TRIGGERBOT","SHIELD BREAKER","AUTO PLATE WEB","AUTO HITWEB"};
        String[] desc={"Hybrid critical and combo timing","Shield detection and axe switching","Pressure plate + cobweb sequence","Smart HeadWeb / FeetWeb placement"};
        int gap=9,cw=(w()-gap)/2,ch=Math.max(72,Math.min(100,(bottom()-top()-100)/2)),y0=top()+52;
        for(int i=0;i<4;i++){
            int xx=x()+(i%2)*(cw+gap), yy=y0+(i/2)*(ch+10); boolean on=enabled(ids[i]);
            g.fill(xx,yy,xx+cw,yy+ch,CARD); g.fill(xx,yy,xx+cw,yy+2,on?PURPLE:LINE);
            g.text(font,names[i],xx+11,yy+13,WHITE,true);
            g.text(font,desc[i],xx+11,yy+32,MUTED,false);
            g.text(font,"KEY  "+keyName(ids[i]),xx+11,yy+49,BLUE,false);
            g.text(font,on?"● ENABLED":"○ DISABLED",xx+11,yy+ch-17,on?0xFF78E0B5:MUTED,true);
            g.fill(xx+cw-67,yy+ch-24,xx+cw-9,yy+ch-6,on?0xFF35294F:0xFF292D38);
            center(g,on?"ON":"OFF",xx+cw-38,yy+ch-20,on?PURPLE:MUTED);
            g.text(font,"CONFIG  ›",xx+cw-64,yy+13,BLUE,false);
        }
        g.text(font,"F4  OPEN / CLOSE",x(),bottom()-24,MUTED,false);
    }
    private void settings(GuiGraphicsExtractor g){
        g.text(font,"Client settings",x(),top()+20,WHITE,true);
        g.text(font,"MOLEFIGHT  /  Fabric 26.2",x(),top()+40,MUTED,false);
        g.fill(x(),top()+62,x()+w(),top()+116,CARD);
        g.text(font,"MENU KEY",x()+12,top()+73,MUTED,false); g.text(font,"F4",x()+12,top()+92,WHITE,true);
        g.fill(x(),top()+126,x()+w(),top()+180,CARD);
        g.text(font,"CONFIGURATION",x()+12,top()+137,MUTED,false);
        g.text(font,"Every module setting saves automatically.",x()+12,top()+156,WHITE,false);
        g.text(font,"Existing module configs and combat logic are retained.",x(),top()+204,MUTED,false);
    }
    private void config(GuiGraphicsExtractor g){
        g.text(font,title(module),x(),top()+17,WHITE,true); g.text(font,desc(module),x(),top()+34,MUTED,false);
        int tx=x()+w()-74; g.fill(tx,top()+8,tx+70,top()+30,enabled(module)?0xFF35294F:0xFF292D38);
        center(g,enabled(module)?"● ON":"○ OFF",tx+35,top()+14,enabled(module)?PURPLE:MUTED);
        g.text(font,"TOGGLE KEY",x(),top()+53,MUTED,true);
        g.fill(x()+82,top()+45,x()+169,top()+68,0xFF292D38);
        center(g,capture!=null?"PRESS KEY":keyName(module),x()+125,top()+51,BLUE);
        g.fill(x(),top()+78,x()+w(),top()+79,LINE);
        String[] opts=opts(module); int row=22,visible=Math.max(1,(bottom()-top()-108)/row);
        scroll=Math.max(0,Math.min(scroll,Math.max(0,opts.length-visible)));
        for(int i=scroll;i<Math.min(opts.length,scroll+visible);i++){
            int yy=top()+85+(i-scroll)*row;
            g.fill(x(),yy,x()+w(),yy+20,i%2==0?CARD:0xFF141720);
            g.text(font,label(opts[i]),x()+8,yy+6,WHITE,false);
            String val=value(module,opts[i]); int rw=Math.max(64,font.width(val)+18);
            g.fill(x()+w()-rw-5,yy+2,x()+w()-5,yy+18,0xFF292D38);
            center(g,val,x()+w()-rw/2-5,yy+5,BLUE);
        }
        g.text(font,"SCROLL SETTINGS",x(),bottom()-31,MUTED,false);
        g.fill(x(),bottom()-22,x()+70,bottom()-4,0xFF292D38); center(g,"RESET",x()+35,bottom()-18,MUTED);
        g.fill(x()+78,bottom()-22,x()+148,bottom()-4,0xFF292D38); center(g,"BACK",x()+113,bottom()-18,WHITE);
    }
    private static String[] opts(String m){return switch(m){
        case "web"->new String[]{"placement","delayTicks","range","visibleAim","rotationSpeed","smoothRotation","restorePreviousView","smartWebPlacement","headWebPriority","feetWebFallback","headWebDetection","wallAwarePlacement","waterDetection","invalidPlacementProtection","alternativePositionSearch","existingCobwebDetection","alreadyTrappedTargetProtection"};
        case "plate"->new String[]{"visibleAim","rotationSpeed","predictionMs","placementDelay","restoreSlot","smoothRotation","restorePreviousView","waterDetection","invalidPlacementProtection","alternativePositionSearch","existingCobwebDetection","alreadyTrappedTargetProtection"};
        case "trigger"->new String[]{"mode","criticalPriority","comboOptimization","autoJump","targetPlayersOnly","range","attackCooldownPercent","criticalCooldownPercent","pauseWhileEating","pauseWhileDrinking","pauseWhileUsingShield","pauseWhileChargingWeapons","pauseDuringItemUse"};
        default->new String[]{"instantDetection","flickDetection","autoAxeSwitch","visibleSlotSwitching","autoAttack","targetRange","sensitivity","delayMs","diagnostics","restorePreviousWeapon","breakConfirmation","notifications","lastDetectionMs","lastAxeSelectionMs","lastEligibilityMs","lastAttackExecutionMs","lastConfirmationMs","lastDelayReason"};
    };}
    private static String label(String k){return switch(k){
        case "placement"->"Cobweb placement";case "delayTicks","placementDelay"->"Placement delay";case "range","targetRange"->"Target range";
        case "visibleAim"->"Visible aim";case "rotationSpeed"->"Rotation speed";case "smoothRotation"->"Smooth rotation";
        case "restorePreviousView"->"Restore previous view";case "predictionMs"->"Prediction";case "restoreSlot"->"Restore original slot";
        case "smartWebPlacement"->"Smart web placement";case "headWebPriority"->"HeadWeb priority";case "feetWebFallback"->"FeetWeb fallback";
        case "headWebDetection"->"HeadWeb detection";case "wallAwarePlacement"->"Wall-aware placement";case "waterDetection"->"Water detection";
        case "invalidPlacementProtection"->"Invalid placement protection";case "alternativePositionSearch"->"Alternative position search";
        case "existingCobwebDetection"->"Existing cobweb detection";case "alreadyTrappedTargetProtection"->"Already-trapped protection";
        case "mode"->"Attack mode";case "criticalPriority"->"Critical priority";case "comboOptimization"->"Combo optimization";
        case "autoJump"->"Auto jump";case "targetPlayersOnly"->"Players only";case "attackCooldownPercent"->"Attack cooldown";
        case "criticalCooldownPercent"->"Critical cooldown";case "pauseWhileEating"->"Pause while eating";
        case "pauseWhileDrinking"->"Pause while drinking";case "pauseWhileUsingShield"->"Pause while using shield";
        case "pauseWhileChargingWeapons"->"Pause while charging";case "pauseDuringItemUse"->"Pause during item use";
        case "instantDetection"->"Instant detection";case "flickDetection"->"Flick detection";case "autoAxeSwitch"->"Auto axe switch";
        case "visibleSlotSwitching"->"Visible slot switching";case "autoAttack"->"Auto attack";case "sensitivity"->"Detection sensitivity";
        case "restorePreviousWeapon"->"Restore previous weapon";case "breakConfirmation"->"Break confirmation";case "notifications"->"Notifications";
        case "delayMs"->"Additional delay";case "diagnostics"->"Timing diagnostics";
        case "lastDetectionMs"->"Detection time";case "lastAxeSelectionMs"->"Axe selection time";
        case "lastEligibilityMs"->"Attack eligibility time";case "lastAttackExecutionMs"->"Attack execution time";
        case "lastConfirmationMs"->"Confirmation time";case "lastDelayReason"->"Delay reason";
        default->k;};}
    private String value(String m,String k){return switch(k){
        case "placement"->AutoWebConfig.placement.name();case "delayTicks"->AutoWebConfig.delayTicks+" ticks";
        case "range"->(m.equals("web")?AutoWebConfig.range:TriggerBotConfig.range)+" blocks";
        case "visibleAim"->yes(m.equals("web")?AutoWebConfig.visibleAim:MoleFightConfig.visibleAim);
        case "rotationSpeed"->""+(m.equals("web")?AutoWebConfig.rotationSpeed:MoleFightConfig.rotationSpeed);
        case "smoothRotation"->yes(m.equals("web")?AutoWebConfig.smoothRotation:MoleFightConfig.smoothRotation);
        case "restorePreviousView"->yes(m.equals("web")?AutoWebConfig.restorePreviousView:MoleFightConfig.restorePreviousView);
        case "smartWebPlacement"->yes(AutoWebConfig.smartWebPlacement);case "headWebPriority"->yes(AutoWebConfig.headWebPriority);
        case "feetWebFallback"->yes(AutoWebConfig.feetWebFallback);case "headWebDetection"->yes(AutoWebConfig.headWebDetection);
        case "wallAwarePlacement"->yes(AutoWebConfig.wallAwarePlacement);
        case "waterDetection"->yes(m.equals("web")?AutoWebConfig.waterDetection:MoleFightConfig.waterDetection);
        case "invalidPlacementProtection"->yes(m.equals("web")?AutoWebConfig.invalidPlacementProtection:MoleFightConfig.invalidPlacementProtection);
        case "alternativePositionSearch"->yes(m.equals("web")?AutoWebConfig.alternativePositionSearch:MoleFightConfig.alternativePositionSearch);
        case "existingCobwebDetection"->yes(m.equals("web")?AutoWebConfig.existingCobwebDetection:MoleFightConfig.existingCobwebDetection);
        case "alreadyTrappedTargetProtection"->yes(m.equals("web")?AutoWebConfig.alreadyTrappedTargetProtection:MoleFightConfig.alreadyTrappedTargetProtection);
        case "predictionMs"->MoleFightConfig.predictionMs+" ms";case "placementDelay"->MoleFightConfig.placementDelay+" ticks";
        case "restoreSlot"->yes(MoleFightConfig.restoreSlot);case "mode"->TriggerBotConfig.mode.name();
        case "criticalPriority"->yes(TriggerBotConfig.criticalPriority);case "comboOptimization"->yes(TriggerBotConfig.comboOptimization);
        case "autoJump"->yes(TriggerBotConfig.autoJump);case "targetPlayersOnly"->yes(TriggerBotConfig.targetPlayersOnly);
        case "attackCooldownPercent"->TriggerBotConfig.attackCooldownPercent+"%";case "criticalCooldownPercent"->TriggerBotConfig.criticalCooldownPercent+"%";
        case "pauseWhileEating"->yes(TriggerBotConfig.pauseWhileEating);case "pauseWhileDrinking"->yes(TriggerBotConfig.pauseWhileDrinking);
        case "pauseWhileUsingShield"->yes(TriggerBotConfig.pauseWhileUsingShield);case "pauseWhileChargingWeapons"->yes(TriggerBotConfig.pauseWhileChargingWeapons);
        case "pauseDuringItemUse"->yes(TriggerBotConfig.pauseDuringItemUse);case "instantDetection"->yes(ShieldBreakerConfig.instantDetection);
        case "flickDetection"->yes(ShieldBreakerConfig.flickDetection);case "autoAxeSwitch"->yes(ShieldBreakerConfig.autoAxeSwitch);
        case "visibleSlotSwitching"->yes(ShieldBreakerConfig.visibleSlotSwitching);case "autoAttack"->yes(ShieldBreakerConfig.autoAttack);
        case "targetRange"->ShieldBreakerConfig.targetRange+" blocks";case "sensitivity"->ShieldBreakerConfig.sensitivity+"/10";
        case "restorePreviousWeapon"->yes(ShieldBreakerConfig.restorePreviousWeapon);case "breakConfirmation"->yes(ShieldBreakerConfig.breakConfirmation);
        case "notifications"->yes(ShieldBreakerConfig.notifications);
        case "delayMs"->ShieldBreakerConfig.delayMs+" ms";case "diagnostics"->yes(ShieldBreakerConfig.diagnostics);
        case "lastDetectionMs"->ShieldBreakerConfig.lastDetectionMs+" ms";
        case "lastAxeSelectionMs"->ShieldBreakerConfig.lastAxeSelectionMs+" ms";
        case "lastEligibilityMs"->ShieldBreakerConfig.lastEligibilityMs+" ms";
        case "lastAttackExecutionMs"->ShieldBreakerConfig.lastAttackExecutionMs+" ms";
        case "lastConfirmationMs"->ShieldBreakerConfig.lastConfirmationMs+" ms";
        case "lastDelayReason"->ShieldBreakerConfig.lastDelayReason;default->"";};}
    private static String yes(boolean b){return b?"ON":"OFF";}
    private static boolean enabled(String m){return switch(m){case "web"->AutoWebConfig.enabled;case "plate"->MoleFightConfig.enabled;case "trigger"->TriggerBotConfig.enabled;default->ShieldBreakerConfig.enabled;};}
    private static String title(String m){return switch(m){case "web"->"AUTO HITWEB";case "plate"->"AUTO PLATE WEB";case "trigger"->"TRIGGERBOT";default->"SHIELD BREAKER";};}
    private static String desc(String m){return switch(m){case "web"->"Attack-triggered cobweb placement";case "plate"->"Pressure plate followed by cobweb";case "trigger"->"Hybrid critical and combo timing";default->"Detect shield use and switch to axe";};}
    private static String keyName(String m){int k=switch(m){case "web"->AutoWebConfig.toggleKey;case "plate"->MoleFightConfig.toggleKey;case "trigger"->TriggerBotConfig.toggleKey;default->ShieldBreakerConfig.toggleKey;};return k<0?"UNBOUND":InputConstants.Type.KEYSYM.getOrCreate(k).getDisplayName().getString();}
    private void toggle(){switch(module){case "web"->{AutoWebConfig.enabled=!AutoWebConfig.enabled;AutoWebConfig.save();}case "plate"->{MoleFightConfig.enabled=!MoleFightConfig.enabled;MoleFightConfig.save();}case "trigger"->{TriggerBotConfig.enabled=!TriggerBotConfig.enabled;TriggerBotConfig.save();}default->{ShieldBreakerConfig.enabled=!ShieldBreakerConfig.enabled;ShieldBreakerConfig.save();}}}
    private void save(){switch(module){case "web"->AutoWebConfig.save();case "plate"->MoleFightConfig.save();case "trigger"->TriggerBotConfig.save();default->ShieldBreakerConfig.save();}}
    private void change(String k){switch(k){
        case "placement"->AutoWebConfig.placement=AutoWebConfig.placement==AutoWebConfig.Placement.FEET?AutoWebConfig.Placement.HEAD:AutoWebConfig.Placement.FEET;
        case "delayTicks"->AutoWebConfig.delayTicks=(AutoWebConfig.delayTicks+1)%4;
        case "range"->{if(module.equals("web"))AutoWebConfig.range=AutoWebConfig.range>=6?2:AutoWebConfig.range+1;else TriggerBotConfig.range=TriggerBotConfig.range>=6?2:TriggerBotConfig.range+0.5f;}
        case "visibleAim"->{if(module.equals("web"))AutoWebConfig.visibleAim=!AutoWebConfig.visibleAim;else MoleFightConfig.visibleAim=!MoleFightConfig.visibleAim;}
        case "rotationSpeed"->{if(module.equals("web"))AutoWebConfig.rotationSpeed=AutoWebConfig.rotationSpeed>=60?5:AutoWebConfig.rotationSpeed+5;else MoleFightConfig.rotationSpeed=MoleFightConfig.rotationSpeed>=60?5:MoleFightConfig.rotationSpeed+5;}
        case "smoothRotation"->{if(module.equals("web"))AutoWebConfig.smoothRotation=!AutoWebConfig.smoothRotation;else MoleFightConfig.smoothRotation=!MoleFightConfig.smoothRotation;}
        case "restorePreviousView"->{if(module.equals("web"))AutoWebConfig.restorePreviousView=!AutoWebConfig.restorePreviousView;else MoleFightConfig.restorePreviousView=!MoleFightConfig.restorePreviousView;}
        case "smartWebPlacement"->AutoWebConfig.smartWebPlacement=!AutoWebConfig.smartWebPlacement;
        case "headWebPriority"->AutoWebConfig.headWebPriority=!AutoWebConfig.headWebPriority;
        case "feetWebFallback"->AutoWebConfig.feetWebFallback=!AutoWebConfig.feetWebFallback;
        case "headWebDetection"->AutoWebConfig.headWebDetection=!AutoWebConfig.headWebDetection;
        case "wallAwarePlacement"->AutoWebConfig.wallAwarePlacement=!AutoWebConfig.wallAwarePlacement;
        case "waterDetection"->{if(module.equals("web"))AutoWebConfig.waterDetection=!AutoWebConfig.waterDetection;else MoleFightConfig.waterDetection=!MoleFightConfig.waterDetection;}
        case "invalidPlacementProtection"->{if(module.equals("web"))AutoWebConfig.invalidPlacementProtection=!AutoWebConfig.invalidPlacementProtection;else MoleFightConfig.invalidPlacementProtection=!MoleFightConfig.invalidPlacementProtection;}
        case "alternativePositionSearch"->{if(module.equals("web"))AutoWebConfig.alternativePositionSearch=!AutoWebConfig.alternativePositionSearch;else MoleFightConfig.alternativePositionSearch=!MoleFightConfig.alternativePositionSearch;}
        case "existingCobwebDetection"->{if(module.equals("web"))AutoWebConfig.existingCobwebDetection=!AutoWebConfig.existingCobwebDetection;else MoleFightConfig.existingCobwebDetection=!MoleFightConfig.existingCobwebDetection;}
        case "alreadyTrappedTargetProtection"->{if(module.equals("web"))AutoWebConfig.alreadyTrappedTargetProtection=!AutoWebConfig.alreadyTrappedTargetProtection;else MoleFightConfig.alreadyTrappedTargetProtection=!MoleFightConfig.alreadyTrappedTargetProtection;}
        case "predictionMs"->MoleFightConfig.predictionMs=MoleFightConfig.predictionMs>=500?0:MoleFightConfig.predictionMs+50;
        case "placementDelay"->MoleFightConfig.placementDelay=(MoleFightConfig.placementDelay+1)%6;
        case "restoreSlot"->MoleFightConfig.restoreSlot=!MoleFightConfig.restoreSlot;
        case "mode"->TriggerBotConfig.mode=TriggerBotConfig.Mode.values()[(TriggerBotConfig.mode.ordinal()+1)%3];
        case "criticalPriority"->TriggerBotConfig.criticalPriority=!TriggerBotConfig.criticalPriority;
        case "comboOptimization"->TriggerBotConfig.comboOptimization=!TriggerBotConfig.comboOptimization;
        case "autoJump"->TriggerBotConfig.autoJump=!TriggerBotConfig.autoJump;case "targetPlayersOnly"->TriggerBotConfig.targetPlayersOnly=!TriggerBotConfig.targetPlayersOnly;
        case "attackCooldownPercent"->TriggerBotConfig.attackCooldownPercent=TriggerBotConfig.attackCooldownPercent>=100?50:TriggerBotConfig.attackCooldownPercent+10;
        case "criticalCooldownPercent"->TriggerBotConfig.criticalCooldownPercent=TriggerBotConfig.criticalCooldownPercent>=100?50:TriggerBotConfig.criticalCooldownPercent+10;
        case "pauseWhileEating"->TriggerBotConfig.pauseWhileEating=!TriggerBotConfig.pauseWhileEating;case "pauseWhileDrinking"->TriggerBotConfig.pauseWhileDrinking=!TriggerBotConfig.pauseWhileDrinking;
        case "pauseWhileUsingShield"->TriggerBotConfig.pauseWhileUsingShield=!TriggerBotConfig.pauseWhileUsingShield;case "pauseWhileChargingWeapons"->TriggerBotConfig.pauseWhileChargingWeapons=!TriggerBotConfig.pauseWhileChargingWeapons;
        case "pauseDuringItemUse"->TriggerBotConfig.pauseDuringItemUse=!TriggerBotConfig.pauseDuringItemUse;
        case "instantDetection"->ShieldBreakerConfig.instantDetection=!ShieldBreakerConfig.instantDetection;case "flickDetection"->ShieldBreakerConfig.flickDetection=!ShieldBreakerConfig.flickDetection;
        case "autoAxeSwitch"->ShieldBreakerConfig.autoAxeSwitch=!ShieldBreakerConfig.autoAxeSwitch;case "visibleSlotSwitching"->ShieldBreakerConfig.visibleSlotSwitching=!ShieldBreakerConfig.visibleSlotSwitching;
        case "autoAttack"->ShieldBreakerConfig.autoAttack=!ShieldBreakerConfig.autoAttack;
        case "targetRange"->ShieldBreakerConfig.targetRange=ShieldBreakerConfig.targetRange>=6?2:Math.min(6,ShieldBreakerConfig.targetRange+0.5f);
        case "sensitivity"->ShieldBreakerConfig.sensitivity=ShieldBreakerConfig.sensitivity>=10?1:ShieldBreakerConfig.sensitivity+1;
        case "restorePreviousWeapon"->ShieldBreakerConfig.restorePreviousWeapon=!ShieldBreakerConfig.restorePreviousWeapon;
        case "breakConfirmation"->ShieldBreakerConfig.breakConfirmation=!ShieldBreakerConfig.breakConfirmation;case "notifications"->ShieldBreakerConfig.notifications=!ShieldBreakerConfig.notifications;
        case "delayMs"->ShieldBreakerConfig.delayMs=ShieldBreakerConfig.delayMs==0?25:ShieldBreakerConfig.delayMs==25?50:ShieldBreakerConfig.delayMs==50?100:0;
        case "diagnostics"->ShieldBreakerConfig.diagnostics=!ShieldBreakerConfig.diagnostics;
    }save();}
    private void reset(){switch(module){
        case "web"->{AutoWebConfig.enabled=true;AutoWebConfig.toggleKey=71;AutoWebConfig.placement=AutoWebConfig.Placement.FEET;AutoWebConfig.visibleAim=true;AutoWebConfig.rotationSpeed=18;AutoWebConfig.smoothRotation=true;AutoWebConfig.restorePreviousView=true;AutoWebConfig.delayTicks=0;AutoWebConfig.range=4;AutoWebConfig.smartWebPlacement=true;AutoWebConfig.headWebPriority=true;AutoWebConfig.feetWebFallback=true;AutoWebConfig.headWebDetection=true;AutoWebConfig.wallAwarePlacement=true;AutoWebConfig.waterDetection=true;AutoWebConfig.invalidPlacementProtection=true;AutoWebConfig.alternativePositionSearch=false;AutoWebConfig.existingCobwebDetection=true;AutoWebConfig.alreadyTrappedTargetProtection=true;}
        case "plate"->{MoleFightConfig.enabled=true;MoleFightConfig.toggleKey=72;MoleFightConfig.rotationSpeed=18;MoleFightConfig.predictionMs=100;MoleFightConfig.placementDelay=0;MoleFightConfig.restoreSlot=true;MoleFightConfig.visibleAim=true;MoleFightConfig.smoothRotation=true;MoleFightConfig.restorePreviousView=true;MoleFightConfig.waterDetection=true;MoleFightConfig.invalidPlacementProtection=true;MoleFightConfig.alternativePositionSearch=false;MoleFightConfig.existingCobwebDetection=true;MoleFightConfig.alreadyTrappedTargetProtection=true;}
        case "trigger"->{TriggerBotConfig.enabled=false;TriggerBotConfig.toggleKey=82;TriggerBotConfig.mode=TriggerBotConfig.Mode.HYBRID;TriggerBotConfig.criticalPriority=true;TriggerBotConfig.comboOptimization=true;TriggerBotConfig.autoJump=false;TriggerBotConfig.targetPlayersOnly=true;TriggerBotConfig.range=3.5f;TriggerBotConfig.attackCooldownPercent=100;TriggerBotConfig.criticalCooldownPercent=100;TriggerBotConfig.pauseWhileEating=true;TriggerBotConfig.pauseWhileDrinking=true;TriggerBotConfig.pauseWhileUsingShield=true;TriggerBotConfig.pauseWhileChargingWeapons=true;TriggerBotConfig.pauseDuringItemUse=true;}
        default->{ShieldBreakerConfig.enabled=false;ShieldBreakerConfig.toggleKey=66;ShieldBreakerConfig.instantDetection=true;ShieldBreakerConfig.flickDetection=true;ShieldBreakerConfig.autoAxeSwitch=true;ShieldBreakerConfig.visibleSlotSwitching=true;ShieldBreakerConfig.autoAttack=true;ShieldBreakerConfig.targetRange=4.5f;ShieldBreakerConfig.sensitivity=5;ShieldBreakerConfig.delayMs=0;ShieldBreakerConfig.diagnostics=false;ShieldBreakerConfig.restorePreviousWeapon=true;ShieldBreakerConfig.breakConfirmation=true;ShieldBreakerConfig.notifications=true;}
    }save();AutoWebClient.syncKeyMappings();scroll=0;}

    @Override public boolean mouseClicked(MouseButtonEvent e,boolean dbl){
        int mx=(int)e.x(),my=(int)e.y(),b=e.button();
        if(capture!=null)return true;
        if(mx<left()+side()){
            if(my>=top()+55&&my<top()+120){page="dashboard";module="";scroll=0;return true;}
            if(my>=top()+120&&my<top()+155){page="settings";module="";return true;}
        }
        if(page.equals("dashboard")){
            String[] ids={"trigger","shield","plate","web"};int gap=9,cw=(w()-gap)/2,ch=Math.max(72,Math.min(100,(bottom()-top()-100)/2)),y0=top()+52;
            for(int i=0;i<4;i++){int xx=x()+(i%2)*(cw+gap),yy=y0+(i/2)*(ch+10);
                if(mx>=xx&&mx<=xx+cw&&my>=yy&&my<=yy+ch){
                    module=ids[i];
                    if(b==1&&my>=yy+43&&my<=yy+64){capture=module;return true;}
                    if(b==1||(mx>xx+cw-75&&my<yy+29)){page="config";scroll=0;}
                    else toggle();
                    return true;
                }}
        }else if(page.equals("config")){
            if(mx>=x()+w()-80&&my>=top()+5&&my<=top()+34){toggle();return true;}
            if(mx>=x()+78&&mx<=x()+174&&my>=top()+40&&my<=top()+74){capture=module;return true;}
            if(my>=bottom()-25&&my<=bottom()-2){if(mx<=x()+74){reset();return true;}if(mx<=x()+155){page="dashboard";module="";return true;}}
            int row=22,vis=Math.max(1,(bottom()-top()-108)/row),idx=(my-(top()+85))/row+scroll;
            if(my>=top()+85&&idx>=scroll&&idx<Math.min(opts(module).length,scroll+vis)&&mx>=x()&&mx<=x()+w()){change(opts(module)[idx]);return true;}
        }else if(page.equals("settings")){page="dashboard";return true;}
        return super.mouseClicked(e,dbl);
    }
    @Override public boolean mouseScrolled(double mx,double my,double h,double v){if(page.equals("config"))scroll=Math.max(0,Math.min(Math.max(0,opts(module).length-1),scroll+(v<0?2:-2)));return true;}
    private static boolean keyInUse(int key,String owner) {
        if(key==InputConstants.KEY_F4)return true;
        if(!owner.equals("web")&&AutoWebConfig.toggleKey==key)return true;
        if(!owner.equals("plate")&&MoleFightConfig.toggleKey==key)return true;
        if(!owner.equals("trigger")&&TriggerBotConfig.toggleKey==key)return true;
        return !owner.equals("shield")&&ShieldBreakerConfig.toggleKey==key;
    }
    @Override public boolean keyPressed(KeyEvent e){
        if(capture!=null){
            if(e.key()==InputConstants.KEY_ESCAPE){capture=null;return true;}
            int k=e.key();
            if(k==InputConstants.KEY_BACKSPACE||k==InputConstants.KEY_DELETE)k=-1;
            else if(k<0||keyInUse(k,capture))return true;
            switch(capture){
                case "web"->{AutoWebConfig.toggleKey=k;AutoWebConfig.save();}
                case "plate"->{MoleFightConfig.toggleKey=k;MoleFightConfig.save();}
                case "trigger"->{TriggerBotConfig.toggleKey=k;TriggerBotConfig.save();}
                default->{ShieldBreakerConfig.toggleKey=k;ShieldBreakerConfig.save();}
            }
            AutoWebClient.syncKeyMappings();capture=null;return true;
        }
        if(e.key()==InputConstants.KEY_ESCAPE){if(page.equals("dashboard"))onClose();else{page="dashboard";module="";}return true;}return super.keyPressed(e);
    }
    private static void center(GuiGraphicsExtractor g,String s,int x,int y,int c){g.text(Minecraft.getInstance().font,s,x-Minecraft.getInstance().font.width(s)/2,y,c,true);}
}
