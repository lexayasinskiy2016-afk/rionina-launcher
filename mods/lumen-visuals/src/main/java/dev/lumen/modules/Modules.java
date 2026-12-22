package dev.lumen.modules;

import dev.lumen.core.Module;
import java.util.List;

/** Реестр: чтобы добавить функцию, создай поле и впиши его в ALL. */
public final class Modules {
    private Modules() {}

    public static final Client.ThemeModule THEME = new Client.ThemeModule();
    public static final Client.Mobile MOBILE = new Client.Mobile();
    public static final Client.Sounds SOUNDS = new Client.Sounds();
    public static final Client.ServerStats STATS = new Client.ServerStats();

    public static final World.Ambient AMBIENT = new World.Ambient();
    public static final World.BlockOutline OUTLINE = new World.BlockOutline();
    public static final World.Time TIME = new World.Time();
    public static final World.Weather WEATHER = new World.Weather();
    public static final World.CustomFog FOG = new World.CustomFog();
    public static final World.SkyColor SKY = new World.SkyColor();
    public static final World.Fullbright BRIGHT = new World.Fullbright();

    public static final Combat.TargetMark MARK = new Combat.TargetMark();
    public static final Combat.HitColor HIT_COLOR = new Combat.HitColor();
    public static final Combat.Crosshair CROSSHAIR = new Combat.Crosshair();

    public static final Hand.ViewModel VIEW = new Hand.ViewModel();
    public static final Hand.Swing SWING = new Hand.Swing();
    public static final Hand.Zoom ZOOM = new Hand.Zoom();
    public static final Hand.Aspect ASPECT = new Hand.Aspect();
    public static final Hand.ThirdPerson THIRD = new Hand.ThirdPerson();
    public static final Hand.NoRender NO_RENDER = new Hand.NoRender();
    public static final Players.Size SIZE = new Players.Size();
    public static final Pvp.ItemSize ITEM_SIZE = new Pvp.ItemSize();
    public static final Pvp.PlayerCard CARD = new Pvp.PlayerCard();
    public static final Pvp.Supplies SUPPLIES = new Pvp.Supplies();
    public static final Hud.Potions POTIONS = new Hud.Potions();

    public static final Extra.Totems TOTEMS = new Extra.Totems();
    public static final Extra.FightStats FIGHT = new Extra.FightStats();
    public static final Extra.Cape CAPE = new Extra.Cape();
    public static final Extra.GroundItems GROUND_ITEMS = new Extra.GroundItems();
    public static final Extra.SmoothCamera SMOOTH_CAMERA = new Extra.SmoothCamera();
    public static final Extra.MotionBlur BLUR = new Extra.MotionBlur();
    public static final Extra.SmoothMenus MENUS = new Extra.SmoothMenus();
    public static final Extra.MenuBackground MENU_BG = new Extra.MenuBackground();
    public static final Extra.Chat CHAT = new Extra.Chat();
    public static final Extra.FriendsModule FRIENDS = new Extra.FriendsModule();

    public static final Scene.NiceSky NICE_SKY = new Scene.NiceSky();
    public static final Scene.NiceWeather NICE_WEATHER = new Scene.NiceWeather();
    public static final Scene.BreakFx BREAK = new Scene.BreakFx();
    public static final Scene.Festive FESTIVE = new Scene.Festive();
    public static final Scene.RainbowArmor RAINBOW = new Scene.RainbowArmor();
    public static final Scene.Glint GLINT = new Scene.Glint();
    public static final Scene.Orbit ORBIT = new Scene.Orbit();
    public static final Scene.NicePhoto PHOTO = new Scene.NicePhoto();
    public static final Scene.Emotes EMOTES = new Scene.Emotes();
    public static final Tools.ChestSearch SEARCH = new Tools.ChestSearch();
    public static final Tools.ShulkerView SHULKER = new Tools.ShulkerView();
    public static final Tools.ChestMemoryModule CHESTS = new Tools.ChestMemoryModule();
    public static final Tools.Calculator CALC = new Tools.Calculator();
    public static final Tools.Quick QUICK = new Tools.Quick();
    public static final Tools.Voice VOICE = new Tools.Voice();
    public static final Tools.Replay REPLAY = new Tools.Replay();
    public static final Tools.LoadingScreen LOADING = new Tools.LoadingScreen();
    public static final Tools.MainMenu MAIN_MENU = new Tools.MainMenu();

    public static final List<Module> ALL = List.of(
        new Hud.Watermark(), new Hud.TargetHud(), new Hud.ModuleList(), new Hud.Keys(), new Hud.Armor(), POTIONS,
        new Hud.Coords(), new Hud.Speed(), new Hud.Compass(), new Hud.Session(), new Hud.Cooldown(), new Hud.Combo(), new Hud.Held(), CHAT, new Extra.NowPlaying(), new Tools.MiniMap(),
        AMBIENT, OUTLINE, TIME, WEATHER, FOG, SKY, BRIGHT, GROUND_ITEMS, NICE_SKY, NICE_WEATHER, BREAK, FESTIVE,
        CARD, ITEM_SIZE, SUPPLIES, new Pvp.LowHealth(), Pvp.BANNER, MARK, new Combat.HitParticles(), new Combat.HitBubble(), new Combat.DamageNumbers(), new Combat.KillEffect(),
        new Pvp.HitSound(), new Pvp.KillSound(), new Extra.LowHpSound(), new Extra.DeathSound(), TOTEMS, FIGHT, REPLAY, new Tools.BattleMusic(), VOICE, HIT_COLOR, CROSSHAIR,
        new Players.ChinaHat(), new Players.Halo(), new Players.Trail(), new Players.JumpCircles(), new Players.Wings(),
        new Players.Orbit(), new Players.Aura(), new Players.StepParticles(), CAPE, SIZE, new Scene.Pet(), EMOTES, new Scene.Footprints(), RAINBOW, GLINT,
        VIEW, SWING, ZOOM, ASPECT, THIRD, NO_RENDER, MENUS, MENU_BG, MAIN_MENU, LOADING, SMOOTH_CAMERA, BLUR, PHOTO, ORBIT,
        new Points.Marks(), new Points.Navigator(), new Points.Death(), new Extra.TimerHud(), FRIENDS, new Tools.Profile(), CHESTS, SEARCH, SHULKER, QUICK, new Tools.NotesHud(), CALC,
        THEME, MOBILE, SOUNDS, new Tools.Toasts(), STATS);
}
