package com.widedot.calendar;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.widedot.calendar.display.InputManager;
import com.widedot.calendar.display.DisplayConfig;
import com.widedot.calendar.display.ViewportManager;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.HdpiUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.ObjectMap;
import com.widedot.calendar.config.Config;
import com.widedot.calendar.config.ThemeManager;
import com.widedot.calendar.data.Theme;
import com.widedot.calendar.screens.TransitionScreen;
import com.widedot.calendar.utils.CarlitoFontManager;
import com.widedot.calendar.ui.DialogueManager;

/**
 * Écran principal du calendrier de l'Avent
 * Affiche la grille de 24 cases et gère les interactions
 */
public class AdventCalendarScreen implements Screen {

    // Constants - utiliser le système centralisé
    // WORLD_WIDTH et WORLD_HEIGHT sont maintenant gérés par DisplayConfig et ViewportManager
    private static final float DOOR_SLIDE_SPEED = 2.0f;
    private static final float DRAG_THRESHOLD = 10f;
    private static final int FALLBACK_TEXTURE_SIZE = 64;
    
    // Resource paths
    private static final String FOREGROUND_TEXTURE_PATH = "images/calendar/foreground.png";
    private static final String SHADOW_TEXTURE_PATH = "images/calendar/shadow.png";
    private static final String MASK_JSON_PATH = "images/calendar/mask.json";
    private static final String DOOR_IMAGE_PATH_PREFIX = "images/calendar/door-";
    private static final String ARROW_TEXTURE_PATH = "images/calendar/arrow.png";
    private static final String KETCHUP_TEXTURE_PATH = "images/calendar/ketchup.png";
    private static final String STAR_TEXTURE_PATH = "images/calendar/star.png";
    private static final String KEY_YES_TEXTURE_PATH = "images/calendar/key-yes.png";
    private static final String KEY_NO_TEXTURE_PATH = "images/calendar/key-no.png";
    private static final String LOCKED_SOUND_PATH = "audio/locked.mp3";
    private static final String OPEN_SOUND_PATH = "audio/open2.mp3";
    private static final String ENTER_SOUND_PATH = "audio/enter.mp3";
    private static final String WIN_SOUND_PATH = "audio/win.mp3";
    private static final String CLOSE_SOUND_PATH = "audio/close.mp3";

    // Core components
    private final AdventCalendarGame adventGame;
    private final OrthographicCamera camera;
    private Viewport viewport;
    private final SpriteBatch batch;
    private final BitmapFont font;
    private final ThemeManager themeManager;

    // Textures
    private final Texture foregroundTexture;
    private final Texture shadowTexture;
    private final Texture arrowTexture;
    private Texture ketchupTexture;
    private Texture starTexture;
    private Texture keyYesTexture;
    private Texture keyNoTexture;
    private final ObjectMap<String, Texture> themeIconTextures = new ObjectMap<>();
    private final ObjectMap<Integer, Texture> doorTextures = new ObjectMap<>();

    // Sounds
    private Sound lockedSound;
    private Sound openSound;
    private Sound enterSound;
    private Sound winSound;
    private Sound closeSound;
    
    // Help icons state
    private boolean showHelpIcons = false;
    private float helpIconsAlpha = 0.0f;
    private float helpIconsFadeTimer = 0.0f;
    private static final float HELP_ICONS_FADE_DURATION = 0.3f;
    private static final float HELP_ICONS_SCALE = 0.20f;
    private Rectangle keyYesBounds;
    private Rectangle keyNoBounds;
    private int accessibleDayId = -1; // Case accessible actuellement

    // Door system
    private final Array<DoorPosition> originalDoorPositions = new Array<>();
    private final ObjectMap<Integer, Rectangle> boxes = new ObjectMap<>();
    private final ObjectMap<Integer, Float> doorSlideProgress = new ObjectMap<>();
    private final ObjectMap<Integer, Boolean> doorSliding = new ObjectMap<>();
    
    // Arrow animation
    private float arrowAnimationTime = 0f;
    private static final float ARROW_ANIMATION_SPEED = 2.0f;
    private static final float ARROW_AMPLITUDE = 8.0f;
    private static final float ARROW_ZOOM_MIN = 0.8f;  // Zoom minimum (en haut)
    private static final float ARROW_ZOOM_MAX = 1.2f; // Zoom maximum (en bas)

    // Camera and input
    private boolean isDragging = false;
    private boolean touchProcessed = false;
    private float lastTouchScreenX = 0f;
    private float initialTouchScreenX = 0f;
    private final Vector3 touchPos = new Vector3();
    private InputAdapter inputProcessor;
    
    // Intro dialogue
    private DialogueManager introDialogue;
    private boolean introShown = false;
    private boolean introStarted = false;
    
    // Outro dialogue
    private DialogueManager outroDialogue;
    private boolean outroShown = false;
    private boolean outroStarted = false;
    
    // Ketchup image overlay
    private float ketchupAlpha = 1.0f;
    private boolean ketchupFadingOut = false;
    private static final float KETCHUP_FADE_OUT_DURATION = 1.0f; // Durée du fade out en secondes
    private float ketchupFadeOutTimer = 0.0f;
    
    // Star interactive element
    private Rectangle starBounds;
    private float starRelativeX;
    private float starRelativeY;
    private float starRelativeWidth;
    private float starRelativeHeight;
    private boolean starVisible = true;
    private DialogueManager starDialogue;

    /**
     * Door position data structure for JSON-based layout
     */
    private static class DoorPosition {
        public final int dayId;
        public final float originalX;
        public final float originalY;
        public final float originalWidth;
        public final float originalHeight;

        public DoorPosition(int dayId, float originalX, float originalY, float originalWidth, float originalHeight) {
            this.dayId = dayId;
            this.originalX = originalX;
            this.originalY = originalY;
            this.originalWidth = originalWidth;
            this.originalHeight = originalHeight;
        }
    }

    /**
     * Constructor for AdventCalendarGame
     */
    public AdventCalendarScreen(AdventCalendarGame adventGame) {
        this(adventGame, adventGame);
    }

    /**
     * Constructor for Game (with cast)
     */
    public AdventCalendarScreen(Game game) {
        this(game, (AdventCalendarGame) game);
    }

    /**
     * Main constructor - all initialization logic centralized here
     */
    private AdventCalendarScreen(Game game, AdventCalendarGame adventGame) {
        Gdx.app.log("AdventCalendarScreen", "Initializing screen");
        
        this.adventGame = adventGame;
        this.themeManager = ThemeManager.getInstance();

        // Initialize core components avec le système centralisé
        this.camera = new OrthographicCamera();
        this.viewport = ViewportManager.createViewport(camera);
        this.camera.position.x = DisplayConfig.WORLD_WIDTH / 2;
        this.camera.update();

        this.batch = new SpriteBatch();
        CarlitoFontManager.initialize();
        this.font = CarlitoFontManager.getFont();

        // Load resources
        this.foregroundTexture = loadTextureSafe(FOREGROUND_TEXTURE_PATH);
        this.shadowTexture = loadTextureSafe(SHADOW_TEXTURE_PATH);
        this.arrowTexture = loadTextureSafe(ARROW_TEXTURE_PATH);
        this.ketchupTexture = loadTextureSafe(KETCHUP_TEXTURE_PATH);
        this.starTexture = loadTextureSafe(STAR_TEXTURE_PATH);
        this.keyYesTexture = loadTextureSafe(KEY_YES_TEXTURE_PATH);
        this.keyNoTexture = loadTextureSafe(KEY_NO_TEXTURE_PATH);
        loadSounds();
        
        // Initialiser les bounds des icônes
        this.keyYesBounds = new Rectangle();
        this.keyNoBounds = new Rectangle();

        // Initialize door system
        initializeDoorSystem();
        
        // Initialize star position
        initializeStarPosition();

        // Set initial window size
        resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        
        // Create input processor for better HTML compatibility
        createInputProcessor();
        
        // Initialize intro dialogue
        initializeIntro();
        
        // Initialize outro dialogue if needed (will be checked in show())
    }
    
    /**
     * Initialize the intro dialogue sequence
     */
    private void initializeIntro() {
        // Vérifier si l'intro a déjà été jouée
        if (adventGame.isIntroPlayed()) {
            Gdx.app.log("AdventCalendarScreen", "Intro déjà jouée, passage direct au calendrier");
            introShown = true;
            return;
        }
        
        try {
            introDialogue = new DialogueManager("conversations/intro.json", "intro", viewport);
            // Le fade out sera déclenché automatiquement quand le dialogue n'est plus visible
            // (géré dans la méthode render())
            introStarted = true;
        } catch (Exception e) {
            Gdx.app.error("AdventCalendarScreen", "Erreur lors de l'initialisation de l'intro: " + e.getMessage());
            e.printStackTrace();
            // Si l'intro ne peut pas être chargée, on passe directement au calendrier
            introShown = true;
            adventGame.setIntroPlayed(true);
        }
    }
    
    /**
     * Initialize star position from absolute coordinates
     * Les coordonnées sont déjà dans le système avec Y inversé (comme LibGDX)
     */
    private void initializeStarPosition() {
        if (starTexture == null || foregroundTexture == null) {
            return;
        }
        
        // Coordonnées absolues de l'étoile dans l'image foreground originale
        // x: 3232, y: 1139 (y déjà inversé, donc en bas de l'image)
        float absoluteX = 3231f;
        float absoluteY = 1032f;
        float absoluteWidth = starTexture.getWidth();
        float absoluteHeight = starTexture.getHeight();
        
        // Convertir en coordonnées relatives (0-1) comme pour les portes
        // Pour X : conversion simple
        starRelativeX = absoluteX / foregroundTexture.getWidth();
        
        // Pour Y : comme le y est déjà inversé (en bas), on convertit directement
        // Le point (0,0) de l'image est en bas à gauche dans LibGDX
        starRelativeY = absoluteY / foregroundTexture.getHeight();
        
        // Largeur et hauteur relatives
        starRelativeWidth = absoluteWidth / foregroundTexture.getWidth();
        starRelativeHeight = absoluteHeight / foregroundTexture.getHeight();
        
        // Créer le rectangle pour la détection de clic
        starBounds = new Rectangle();
        updateStarPosition();
        
        Gdx.app.log("AdventCalendarScreen", "Star initialized at absolute position: (" + absoluteX + ", " + absoluteY + ")");
        Gdx.app.log("AdventCalendarScreen", "Star relative position: (" + starRelativeX + ", " + starRelativeY + ") size: (" + starRelativeWidth + ", " + starRelativeHeight + ")");
    }
    
    /**
     * Update star position based on current foreground scaling
     * Recalcule la position en tenant compte du scale et du recadrage dynamique du viewport
     */
    private void updateStarPosition() {
        if (starBounds == null || starTexture == null) {
            return;
        }
        
        // Utiliser le même système que pour les portes : calculer les dimensions du foreground
        // et convertir les coordonnées relatives en coordonnées absolues dans le viewport
        ForegroundDimensions dims = calculateForegroundDimensions();
        
        // Convertir les coordonnées relatives en coordonnées absolues dans le viewport
        float starX = dims.x + (starRelativeX * dims.width);
        float starY = dims.y + (starRelativeY * dims.height);
        float starWidth = starRelativeWidth * dims.width;
        float starHeight = starRelativeHeight * dims.height;
        
        starBounds.set(starX, starY, starWidth, starHeight);
    }
    
    /**
     * Initialize the outro dialogue sequence
     */
    private void initializeOutro() {
        // Vérifier si on vient juste de gagner le jour 24
        if (!adventGame.hasJustWonDay24()) {
            Gdx.app.log("AdventCalendarScreen", "Pas de victoire récente du jour 24, pas d'outro");
            outroShown = true;
            return;
        }
        
        try {
            outroDialogue = new DialogueManager("conversations/outro.json", "outro", viewport);
            // Configurer le callback pour lancer le générique de fin
            outroDialogue.setEndCallback(() -> {
                Gdx.app.log("AdventCalendarScreen", "Outro terminé, lancement du générique de fin");
                adventGame.clearJustWonDay24();
                outroShown = true;
                
                // Lancer l'écran de crédits
                com.widedot.calendar.screens.CreditsScreen creditsScreen = 
                    new com.widedot.calendar.screens.CreditsScreen(adventGame, "credits.json");
                adventGame.setScreen(new com.widedot.calendar.screens.TransitionScreen(adventGame, creditsScreen));
            });
            outroStarted = true;
            Gdx.app.log("AdventCalendarScreen", "Outro initialisé et démarré");
        } catch (Exception e) {
            Gdx.app.error("AdventCalendarScreen", "Erreur lors de l'initialisation de l'outro: " + e.getMessage());
            e.printStackTrace();
            // Si l'outro ne peut pas être chargée, réinitialiser le flag quand même
            outroShown = true;
            adventGame.clearJustWonDay24();
        }
    }

    /**
     * Load all sound resources
     */
    private void loadSounds() {
        this.lockedSound = loadSoundSafe(LOCKED_SOUND_PATH);
        this.openSound = loadSoundSafe(OPEN_SOUND_PATH);
        this.enterSound = loadSoundSafe(ENTER_SOUND_PATH);
        this.winSound = loadSoundSafe(WIN_SOUND_PATH);
        this.closeSound = loadSoundSafe(CLOSE_SOUND_PATH);
    }
    
    /**
     * Trouve la case accessible actuellement (canUnlock && canOpen && score == 0 && isVisited)
     * @return Le dayId de la case accessible, ou -1 si aucune
     */
    private int findAccessibleDay() {
        for (int dayId = 1; dayId <= 24; dayId++) {
            boolean canUnlock = adventGame.canUnlock(dayId);
            boolean canOpen = dayId == 1 || adventGame.getScore(dayId - 1) > 0;
            int score = adventGame.getScore(dayId);
            boolean isVisited = adventGame.isVisited(dayId);
            
            if (canUnlock && canOpen && score == 0 && isVisited) {
                return dayId;
            }
        }
        return -1;
    }

    /**
     * Initialize the door system from JSON data
     */
    private void initializeDoorSystem() {
        try {
            JsonReader jsonReader = new JsonReader();
            JsonValue maskData = jsonReader.parse(Gdx.files.internal(MASK_JSON_PATH));
            
            int doorNumber = 1;
            Array<Integer> shuffledDays = adventGame.getGameState().getShuffledDays();
            
            for (JsonValue rowData = maskData.child; rowData != null; rowData = rowData.next) {
                JsonValue rectangles = rowData.get("rectangles");
                
                for (JsonValue rectData = rectangles.child; rectData != null; rectData = rectData.next) {
                    int dayId = shuffledDays.get(doorNumber - 1);
                    
                    // Convert absolute JSON coordinates to relative (0-1) coordinates
                    float relativeX = (float) rectData.getInt("x") / foregroundTexture.getWidth();
                    float relativeY = 1.0f - ((float) (rectData.getInt("y") + rectData.getInt("height")) / foregroundTexture.getHeight());
                    float relativeWidth = (float) rectData.getInt("width") / foregroundTexture.getWidth();
                    float relativeHeight = (float) rectData.getInt("height") / foregroundTexture.getHeight();
                    
                    // Store door position and initialize state
                    originalDoorPositions.add(new DoorPosition(dayId, relativeX, relativeY, relativeWidth, relativeHeight));
                    boxes.put(dayId, new Rectangle());
                    doorSlideProgress.put(dayId, 0.0f);
                    doorSliding.put(dayId, false);
                    
                    // Load door texture
                    String doorPath = DOOR_IMAGE_PATH_PREFIX + doorNumber + ".png";
                    doorTextures.put(dayId, loadTextureSafe(doorPath));
                    
                    doorNumber++;
                }
            }
            
            updateDoorPositions();
            
            // Déverrouiller la première case (jour 1 - case de départ)
            int startingDay = 1;
            Gdx.app.log("AdventCalendarScreen", "Is day 1 unlocked before init: " + adventGame.isUnlocked(startingDay));
            if (!adventGame.isUnlocked(startingDay)) {
                adventGame.unlock(startingDay);
                Gdx.app.log("AdventCalendarScreen", "Unlocked starting door (day " + startingDay + ")");
            }
            Gdx.app.log("AdventCalendarScreen", "Is day 1 unlocked after init: " + adventGame.isUnlocked(startingDay));
            
            Gdx.app.log("AdventCalendarScreen", "Loaded " + doorTextures.size + " doors");
            
        } catch (Exception e) {
            Gdx.app.error("AdventCalendarScreen", "Failed to initialize door system", e);
        }
    }

    @Override
    public void render(float delta) {
        // Gestion des touches globales (F11 pour plein écran)
        InputManager.handleGlobalInput();
        
        clearScreen();
        
        // Toujours afficher le calendrier normal - IL RESTE TOUJOURS VISIBLE
        updateDoorAnimations(delta);
        updateArrowAnimation(delta);
        updateCamera();
        
        // CRITIQUE : S'assurer que la couleur du batch est réinitialisée à blanc opaque
        // pour éviter que les modifications de couleur du ketchup n'affectent le calendrier
        batch.setColor(Color.WHITE);
        batch.begin();
        renderPaintingIcons();
        renderForegroundAndShadow();
        renderDoors();
        renderArrowAnimations();
        batch.end();
        
        // Rendre l'étoile après tout le reste pour qu'elle soit bien visible par-dessus
        if (starVisible) {
            batch.begin();
            renderStar();
            batch.end();
        }
        
        // Réinitialiser la couleur après le rendu du calendrier pour être sûr
        batch.setColor(Color.WHITE);
        
        // Mettre à jour le fade in des icônes d'aide (TOUJOURS, pas seulement si introDialogue != null)
        if (showHelpIcons) {
            if (helpIconsAlpha < 1.0f) {
                helpIconsFadeTimer += delta;
                if (helpIconsFadeTimer >= HELP_ICONS_FADE_DURATION) {
                    helpIconsAlpha = 1.0f;
                    Gdx.app.log("AdventCalendarScreen", "Help icons fade complete, alpha=1.0");
                } else {
                    helpIconsAlpha = helpIconsFadeTimer / HELP_ICONS_FADE_DURATION;
                    if (helpIconsAlpha > 0.01f) { // Log seulement quand alpha devient visible
                        Gdx.app.log("AdventCalendarScreen", "Help icons fading: timer=" + helpIconsFadeTimer + ", alpha=" + helpIconsAlpha);
                    }
                }
            }
            // Mettre à jour la position des icônes (au cas où le viewport change)
            updateHelpIconsPosition();
        }
        
        // Gérer l'intro et le fade out du ketchup
        if (introDialogue != null) {
            // Mettre à jour le dialogue seulement s'il n'est pas terminé
            if (!introShown) {
                introDialogue.update(delta);
                
                // Vérifier si le dialogue est terminé (non visible et pas de conversation active)
                // Si c'est le cas et que le fade out n'a pas encore commencé, le démarrer
                if (!ketchupFadingOut && !introDialogue.isVisible()) {
                    // Le dialogue est terminé, démarrer le fade out du ketchup
                    ketchupFadingOut = true;
                    ketchupFadeOutTimer = 0.0f;
                    Gdx.app.log("AdventCalendarScreen", "Dialogue intro terminé, démarrage du fade out du ketchup");
                }
            }
            
            // Mettre à jour le fade out de l'image ketchup (même après que l'intro soit terminée)
            if (ketchupFadingOut) {
                ketchupFadeOutTimer += delta;
                if (ketchupFadeOutTimer >= KETCHUP_FADE_OUT_DURATION) {
                    ketchupAlpha = 0.0f;
                    ketchupFadingOut = false;
                    // L'intro est complètement terminée
                    introShown = true;
                    adventGame.setIntroPlayed(true);
                } else {
                    // Calculer l'alpha pour le fade out
                    ketchupAlpha = 1.0f - (ketchupFadeOutTimer / KETCHUP_FADE_OUT_DURATION);
                }
            }
            
            // Afficher l'image ketchup en overlay au-dessus du calendrier mais en dessous du dialogue
            // Utiliser les mêmes règles de scale et position que le background
            // Le ketchup doit rester visible pendant son fade out pour révéler le calendrier en dessous
            if (ketchupTexture != null && ketchupAlpha > 0.0f) {
                // S'assurer que la projection matrix est correctement définie
                batch.setProjectionMatrix(camera.combined);
                batch.begin();
                
                // IMPORTANT : Utiliser un batch séparé ou s'assurer que la couleur ne persiste pas
                // On sauvegarde la couleur actuelle, on dessine le ketchup avec son alpha, puis on restaure
                Color oldColor = new Color(batch.getColor());
                batch.setColor(1.0f, 1.0f, 1.0f, ketchupAlpha);
                
                // Calculer les dimensions en suivant les mêmes règles que le foreground
                ForegroundDimensions ketchupDims = calculateKetchupDimensions();
                batch.draw(ketchupTexture, ketchupDims.x, ketchupDims.y, ketchupDims.width, ketchupDims.height);
                
                // CRITIQUE : Restaurer la couleur à blanc opaque pour ne pas affecter les autres rendus
                batch.setColor(Color.WHITE);
                batch.end();
            }
            
            // Afficher le dialogue par-dessus l'image ketchup (seulement s'il est visible et que l'intro n'est pas terminée)
            if (!introShown && introDialogue.isVisible()) {
                batch.begin();
                introDialogue.draw(batch);
                batch.end();
            }
        }
        
        // Gérer l'outro
        if (outroDialogue != null) {
            // Mettre à jour le dialogue seulement s'il n'est pas terminé
            if (!outroShown) {
                outroDialogue.update(delta);
            }
            
            // Afficher le dialogue (seulement s'il est visible et que l'outro n'est pas terminée)
            if (!outroShown && outroDialogue.isVisible()) {
                batch.begin();
                outroDialogue.draw(batch);
                batch.end();
            }
        }
        
        // Gérer la conversation de l'étoile
        if (starDialogue != null) {
            starDialogue.update(delta);
            
            // Afficher le dialogue si visible
            if (starDialogue.isVisible()) {
                batch.begin();
                starDialogue.draw(batch);
                batch.end();
            }
        }

        
        // Render help icons if visible (après l'étoile mais avant le dialogue)
        // Rendre même si alpha est à 0 (début du fade in)
        if (showHelpIcons) {
            batch.begin();
            renderHelpIcons();
            batch.end();
        }

        // Input is now handled by InputProcessor for better HTML compatibility
        // Touch/click input handled in InputProcessor
    }

    /**
     * Clear the screen with black background
     */
    private void clearScreen() {
        Gdx.gl.glClearColor(0.0f, 0.0f, 0.0f, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
    }

    /**
     * Update camera state
     */
    private void updateCamera() {
        viewport.apply();
        camera.update();
        batch.setProjectionMatrix(camera.combined);
    }

    /**
     * Render painting icons in background
     * Only show images when the game is completed (score > 0)
     */
    private void renderPaintingIcons() {
        for (int dayId = 1; dayId <= 24; dayId++) {
            Rectangle box = boxes.get(dayId);
            if (box == null) continue;

            int score = adventGame.getScore(dayId);
            boolean isVisited = adventGame.isVisited(dayId);
            
            // Only show the image if the game is completed (score > 0)
            if (score > 0) {
                Texture themeIcon = getThemeIconForDay(dayId);
                if (themeIcon != null) {
                    renderScaledIcon(themeIcon, box);
                }
            } else if (isVisited && score == 0) {
                // Debug: Log pour comprendre pourquoi la flèche s'affiche
                if (dayId == 3) {
                    Gdx.app.log("AdventCalendarScreen", "Jour 3: isVisited=" + isVisited + ", score=" + score + " → flèche rouge");
                }
            }
        }
    }

    /**
     * Render an icon scaled to fill its box while maintaining aspect ratio
     */
    private void renderScaledIcon(Texture icon, Rectangle box) {
        float iconAspectRatio = (float) icon.getWidth() / icon.getHeight();
        float boxAspectRatio = box.width / box.height;
        
        float iconWidth, iconHeight;
        if (iconAspectRatio > boxAspectRatio) {
            iconHeight = box.height;
            iconWidth = iconHeight * iconAspectRatio;
        } else {
            iconWidth = box.width;
            iconHeight = iconWidth / iconAspectRatio;
        }
        
        float iconX = box.x + (box.width - iconWidth) / 2;
        float iconY = box.y + (box.height - iconHeight) / 2;
        
        batch.draw(icon, iconX, iconY, iconWidth, iconHeight);
    }

    /**
     * Render foreground image and shadow overlay
     */
    private void renderForegroundAndShadow() {
        ForegroundDimensions dims = calculateForegroundDimensions();
        batch.draw(foregroundTexture, dims.x, dims.y, dims.width, dims.height);
        batch.draw(shadowTexture, dims.x, dims.y, dims.width, dims.height);
    }

    /**
     * Calculate foreground image dimensions and position
     */
    private ForegroundDimensions calculateForegroundDimensions() {
        float aspectRatio = (float) foregroundTexture.getWidth() / foregroundTexture.getHeight();
        float worldWidth = viewport.getWorldWidth();
        float worldHeight = viewport.getWorldHeight();
        float width = worldHeight * aspectRatio;
        float x = (worldWidth - width) / 2;
        return new ForegroundDimensions(x, 0, width, worldHeight);
    }
    
    /**
     * Calculate ketchup image dimensions and position using the same rules as foreground
     */
    private ForegroundDimensions calculateKetchupDimensions() {
        float aspectRatio = (float) ketchupTexture.getWidth() / ketchupTexture.getHeight();
        float worldWidth = viewport.getWorldWidth();
        float worldHeight = viewport.getWorldHeight();
        float width = worldHeight * aspectRatio;
        float x = (worldWidth - width) / 2;
        return new ForegroundDimensions(x, 0, width, worldHeight);
    }

    /**
     * Simple data structure for foreground dimensions
     */
    private static class ForegroundDimensions {
        final float x, y, width, height;
        
        ForegroundDimensions(float x, float y, float width, float height) {
            this.x = x; this.y = y; this.width = width; this.height = height;
        }
    }

    /**
     * Render doors with clipping animation
     */
    private void renderDoors() {
        for (int dayId = 1; dayId <= 24; dayId++) {
            Rectangle box = boxes.get(dayId);
            Texture doorTexture = doorTextures.get(dayId);
            
            if (box == null || doorTexture == null) continue;
            
            DoorState state = getDoorState(dayId);
            if (state.shouldRender()) {
                if (state.isAnimating()) {
                    renderDoorWithClipping(doorTexture, box, state.slideProgress);
            } else {
                    renderDoorNormal(doorTexture, box, state.slideProgress);
                }
            }
        }
    }

    /**
     * Get current state of a door
     * Note: canUnlock n'est pas appelé ici pour éviter les appels répétés dans la boucle de rendu
     * Il sera vérifié seulement lors du clic dans handleDoorClick
     */
    private DoorState getDoorState(int dayId) {
        // Une porte est verrouillée si elle n'est pas déverrouillée
        // On ne vérifie pas canUnlock ici pour éviter les appels répétés dans la boucle de rendu
        // La vérification de canUnlock se fait dans handleDoorClick lors du clic
        boolean isUnlocked = adventGame.isUnlocked(dayId);
        boolean isLocked = !isUnlocked;
        boolean isVisited = adventGame.isVisited(dayId);
        boolean isSliding = doorSliding.get(dayId, false);
        float slideProgress = doorSlideProgress.get(dayId, 0.0f);
        
        return new DoorState(isLocked, isVisited, isSliding, slideProgress);
    }

    /**
     * Door state encapsulation
     */
    private static class DoorState {
        final boolean isLocked, isVisited, isSliding;
        final float slideProgress;
        
        DoorState(boolean isLocked, boolean isVisited, boolean isSliding, float slideProgress) {
            this.isLocked = isLocked;
            this.isVisited = isVisited;
            this.isSliding = isSliding;
            this.slideProgress = slideProgress;
        }
        
        boolean shouldRender() {
            return isLocked || (!isVisited && (isSliding || slideProgress < 1.0f));
        }
        
        boolean isAnimating() {
            return isSliding && slideProgress > 0.0f && slideProgress < 1.0f;
        }
    }

    /**
     * Render door with clipping animation
     */
    private void renderDoorWithClipping(Texture doorTexture, Rectangle box, float slideProgress) {
        batch.flush();
        
        float visibleHeight = box.height * (1.0f - slideProgress);
        float clipTop = box.y + visibleHeight;
        
        Vector3 bottomLeft = new Vector3(box.x, box.y, 0);
        Vector3 topRight = new Vector3(box.x + box.width, clipTop, 0);
        camera.project(bottomLeft);
        camera.project(topRight);
        
        int scissorX = (int) bottomLeft.x;
        int scissorY = (int) bottomLeft.y;
        int scissorWidth = (int) (topRight.x - bottomLeft.x);
        int scissorHeight = (int) (topRight.y - bottomLeft.y);
        
        if (scissorHeight > 0) {
            Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
            HdpiUtils.glScissor(scissorX, scissorY, scissorWidth, scissorHeight);
            
            batch.draw(doorTexture, box.x, box.y, box.width, box.height);
            
            batch.flush();
            Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);
        }
    }

    /**
     * Render door normally (without clipping)
     */
    private void renderDoorNormal(Texture doorTexture, Rectangle box, float slideProgress) {
        float slideOffset = box.height * slideProgress;
        float doorY = box.y - slideOffset;
        batch.draw(doorTexture, box.x, doorY, box.width, box.height);
    }

    /**
     * Update door sliding animations
     */
    private void updateDoorAnimations(float delta) {
        for (int dayId = 1; dayId <= 24; dayId++) {
            if (doorSliding.get(dayId, false)) {
                float progress = doorSlideProgress.get(dayId, 0.0f) + DOOR_SLIDE_SPEED * delta;
                
                if (progress >= 1.0f) {
                    progress = 1.0f;
                    doorSliding.put(dayId, false);
                    // Marquer automatiquement comme visitée à la fin de l'animation
                    // NOTE: Ceci marque la porte comme visitée AVANT qu'on joue au jeu
                    // Le score sera sauvegardé quand le jeu sera gagné
                    adventGame.setVisited(dayId, true);
                }
                
                doorSlideProgress.put(dayId, progress);
            }
        }
    }

    /**
     * Update arrow animation timing
     */
    private void updateArrowAnimation(float delta) {
        arrowAnimationTime += delta * ARROW_ANIMATION_SPEED;
    }

    /**
     * Render arrow animations in foreground for all opened doors but not completed games
     */
    private void renderArrowAnimations() {
        for (int dayId = 1; dayId <= 24; dayId++) {
            Rectangle box = boxes.get(dayId);
            if (box == null) continue;

            // Show arrow animation only for opened doors (visited) but not completed games
            if (adventGame.isVisited(dayId) && adventGame.getScore(dayId) == 0) {
                renderArrowAnimation(box);
            }
        }
    }

    /**
     * Render star overlay
     */
    /**
     * Rend les icônes d'aide (key-yes et key-no)
     */
    private void renderHelpIcons() {
        
        if (keyYesBounds == null || keyNoBounds == null) {
            Gdx.app.log("AdventCalendarScreen", "renderHelpIcons: bounds are null");
            return;
        }
        
        Color oldColor = batch.getColor();
        batch.setColor(1, 1, 1, helpIconsAlpha);
        
        batch.draw(keyYesTexture, keyYesBounds.x, keyYesBounds.y, keyYesBounds.width, keyYesBounds.height);
        batch.draw(keyNoTexture, keyNoBounds.x, keyNoBounds.y, keyNoBounds.width, keyNoBounds.height);
        
        batch.setColor(oldColor);
    }
    
    private void renderStar() {
        if (!starVisible || starTexture == null || starBounds == null) {
            return;
        }
        
        batch.draw(starTexture, starBounds.x, starBounds.y, starBounds.width, starBounds.height);
    }
    
    /**
     * Render arrow animation in the center of the box
     */
    private void renderArrowAnimation(Rectangle box) {
        if (arrowTexture == null) return;
        
        // Calculate sinusoidal movement
        float offsetY = (float) Math.sin(arrowAnimationTime) * ARROW_AMPLITUDE;
        
        // Calculate zoom effect based on position
        // When arrow is at top (sin = -1), zoom is maximum
        // When arrow is at bottom (sin = 1), zoom is minimum
        float sinValue = (float) Math.sin(arrowAnimationTime);
        float zoomFactor = ARROW_ZOOM_MAX - (ARROW_ZOOM_MAX - ARROW_ZOOM_MIN) * (sinValue + 1.0f) / 2.0f;
        
        // Calculate arrow position (in lower part of box)
        float baseArrowSize = Math.min(box.width, box.height) * 0.5f; // 50% of box size
        float arrowSize = baseArrowSize * zoomFactor;
        float arrowX = box.x + (box.width - arrowSize) / 2;
        // Position in lower part: more towards the bottom
        float lowerPartCenter = box.y + box.height * 0.10f; // 5% down the box (lower part)
        float arrowY = lowerPartCenter - arrowSize / 2 + offsetY;
        
        // Draw the arrow
        batch.draw(arrowTexture, arrowX, arrowY, arrowSize, arrowSize);
    }

    /**
     * Create input processor for better HTML compatibility
     */
    private void createInputProcessor() {
        inputProcessor = new InputAdapter() {
            @Override
            public boolean touchDown(int screenX, int screenY, int pointer, int button) {
                if (TransitionScreen.isTransitionActive()) return true;
                
                // Si l'intro est en cours, bloquer les autres interactions mais ne pas gérer le clic ici
                // Le clic sera géré dans touchUp() pour éviter les doubles appels
                if (introDialogue != null && !introShown && introDialogue.isVisible()) {
                    return true; // Bloquer les autres interactions pendant l'intro
                }
                
                // Si l'outro est en cours, bloquer les autres interactions mais ne pas gérer le clic ici
                // Le clic sera géré dans touchUp() pour éviter les doubles appels
                if (outroDialogue != null && !outroShown && outroDialogue.isVisible()) {
                    return true; // Bloquer les autres interactions pendant l'outro
                }
                
                // Si la conversation de l'étoile est en cours, bloquer les autres interactions
                // (sauf si les icônes d'aide sont visibles, elles sont gérées dans processClick)
                if (starDialogue != null && starDialogue.isVisible() && !showHelpIcons) {
                    return true; // Bloquer les autres interactions pendant la conversation
                }
                
                touchPos.set(screenX, screenY, 0);
                viewport.unproject(touchPos);
                lastTouchScreenX = screenX;
                initialTouchScreenX = screenX;
                isDragging = false;
                touchProcessed = false;
                return true;
            }
            
            @Override
            public boolean touchDragged(int screenX, int screenY, int pointer) {
                if (TransitionScreen.isTransitionActive()) return true;
                
                // Bloquer le scroll pendant l'intro
                if (introDialogue != null && !introShown && introDialogue.isVisible()) {
                    return true;
                }
                
                // Bloquer le scroll pendant l'outro
                if (outroDialogue != null && !outroShown && outroDialogue.isVisible()) {
                    return true;
                }
                
                // Bloquer le scroll pendant la conversation de l'étoile
                if (starDialogue != null && starDialogue.isVisible()) {
                    return true;
                }
                
                float currentX = screenX;
                float deltaX = Math.abs(currentX - lastTouchScreenX);
                
                if (!isDragging && deltaX > DRAG_THRESHOLD) {
                    isDragging = true;
                }
                
                if (isDragging) {
                    float screenDelta = lastTouchScreenX - currentX;
                    float worldDelta = screenDelta * (viewport.getWorldWidth() / Gdx.graphics.getWidth());
                    camera.position.x = constrainCameraX(camera.position.x + worldDelta);
                    camera.update();
                    lastTouchScreenX = currentX;
                }
                return true;
            }
            
            @Override
            public boolean touchUp(int screenX, int screenY, int pointer, int button) {
                if (TransitionScreen.isTransitionActive()) return true;
                
                // Si l'intro est en cours, gérer uniquement les clics pour l'intro
                if (introDialogue != null && !introShown && introDialogue.isVisible()) {
                    touchPos.set(screenX, screenY, 0);
                    viewport.unproject(touchPos);
                    // Toujours retourner true pour bloquer les autres interactions pendant l'intro
                    introDialogue.handleClick(touchPos.x, touchPos.y);
                    return true;
                }
                
                // Si l'outro est en cours, gérer uniquement les clics pour l'outro
                if (outroDialogue != null && !outroShown && outroDialogue.isVisible()) {
                    touchPos.set(screenX, screenY, 0);
                    viewport.unproject(touchPos);
                    // Toujours retourner true pour bloquer les autres interactions pendant l'outro
                    outroDialogue.handleClick(touchPos.x, touchPos.y);
                    return true;
                }
                
                // Vérifier les icônes d'aide EN PREMIER (avant le dialogue)
                if (showHelpIcons) {
                    touchPos.set(screenX, screenY, 0);
                    viewport.unproject(touchPos);
                    if (keyYesBounds != null && keyYesBounds.contains(touchPos.x, touchPos.y)) {
                        handleHelpIconClick(true);
                        return true;
                    }
                    if (keyNoBounds != null && keyNoBounds.contains(touchPos.x, touchPos.y)) {
                        handleHelpIconClick(false);
                        return true;
                    }
                    // Si les icônes sont visibles mais le clic n'est pas sur elles, bloquer
                    return true;
                }
                
                // Si la conversation de l'étoile est en cours, gérer uniquement les clics pour la conversation
                if (starDialogue != null && starDialogue.isVisible()) {
                    touchPos.set(screenX, screenY, 0);
                    viewport.unproject(touchPos);
                    // Toujours retourner true pour bloquer les autres interactions pendant la conversation
                    starDialogue.handleClick(touchPos.x, touchPos.y);
                    return true;
                }
                
                // Vérifier si il y a eu un mouvement significatif depuis le début du toucher
                float totalMovement = Math.abs(screenX - initialTouchScreenX);
                
                // Ne traiter comme un clic que s'il n'y a pas eu de drag ET pas de mouvement significatif
                if (!isDragging && totalMovement <= DRAG_THRESHOLD) {
                    processClick();
                }
                
                touchProcessed = true;
                isDragging = false;
                return true;
            }
        };
    }

    /**
     * Handle user input (touch/mouse) - Legacy method for compatibility
     */
    private void handleInput() {
        if (TransitionScreen.isTransitionActive()) return;
        
        // Gestion des raccourcis fullscreen
        handleGlobalInput();
        
        // Input is now handled by InputProcessor for better HTML compatibility
        // This method is kept for compatibility but should not be used
    }

    /**
     * Handle global input (fullscreen toggles)
     * Délègue au gestionnaire centralisé
     */
    private void handleGlobalInput() {
        InputManager.handleGlobalInput();
    }

    /**
     * Toggle between fullscreen and windowed mode
     * @deprecated Cette méthode n'est plus utilisée, la gestion est centralisée dans WindowManager
     */
    @Deprecated
    private void toggleFullscreen() {
        // Cette méthode est conservée pour compatibilité mais n'est plus utilisée
        // La gestion est maintenant centralisée dans WindowManager via InputManager
    }

    /**
     * Handle start of touch
     */
    private void handleTouchStart() {
        touchPos.set(Gdx.input.getX(), Gdx.input.getY(), 0);
        viewport.unproject(touchPos);
        lastTouchScreenX = Gdx.input.getX();
        initialTouchScreenX = Gdx.input.getX();
        isDragging = false;
        touchProcessed = false;
    }

    /**
     * Handle continuing touch (drag detection and camera movement)
     */
    private void handleTouchContinue() {
        float currentX = Gdx.input.getX();
        float deltaX = Math.abs(currentX - lastTouchScreenX);
        
        if (!isDragging && deltaX > DRAG_THRESHOLD) {
            isDragging = true;
        }
        
        if (isDragging) {
            float screenDelta = lastTouchScreenX - currentX;
            float worldDelta = screenDelta * (viewport.getWorldWidth() / Gdx.graphics.getWidth());
            camera.position.x = constrainCameraX(camera.position.x + worldDelta);
            camera.update();
            lastTouchScreenX = currentX;
        }
    }

    /**
     * Handle end of touch (process clicks)
     */
    private void handleTouchEnd() {
        // Vérifier si il y a eu un mouvement significatif depuis le début du toucher
        float totalMovement = Math.abs(Gdx.input.getX() - initialTouchScreenX);
        
        // Ne traiter comme un clic que s'il n'y a pas eu de drag ET pas de mouvement significatif
        if (!isDragging && totalMovement <= DRAG_THRESHOLD) {
            processClick();
        }
        
        touchProcessed = true;
        isDragging = false;
    }

    /**
     * Process click on doors and star
     */
    private void processClick() {
        // Bloquer les clics sur les portes pendant l'intro
        if (introDialogue != null && !introShown && introDialogue.isVisible()) {
            return;
        }
        
        // Bloquer les clics sur les portes pendant l'outro
        if (outroDialogue != null && !outroShown && outroDialogue.isVisible()) {
            return;
        }
        
        // Vérifier le clic sur les icônes d'aide en premier (si visibles)
        // IMPORTANT: Vérifier AVANT de bloquer les clics du dialogue
        if (showHelpIcons) {
            if (keyYesBounds != null && keyYesBounds.contains(touchPos.x, touchPos.y)) {
                handleHelpIconClick(true);
                return;
            }
            if (keyNoBounds != null && keyNoBounds.contains(touchPos.x, touchPos.y)) {
                handleHelpIconClick(false);
                return;
            }
            // Si les icônes sont visibles mais le clic n'est pas sur elles, bloquer
            return;
        }
        
        // Bloquer les clics pendant la conversation de l'étoile (sauf si les icônes sont visibles)
        if (starDialogue != null && starDialogue.isVisible()) {
            return;
        }
        
        // Vérifier le clic sur l'étoile en premier
        if (starVisible && starBounds != null && starBounds.contains(touchPos.x, touchPos.y)) {
            handleStarClick();
            return;
        }
        
        // Vérifier les clics sur les portes
        for (int dayId = 1; dayId <= 24; dayId++) {
            Rectangle box = boxes.get(dayId);
            if (box.contains(touchPos.x, touchPos.y)) {
                handleDoorClick(dayId);
                break;
            }
        }
    }
    
    /**
     * Handle click on star - launch conversation
     */
    private void handleStarClick() {
        // Vérifier qu'il existe une case accessible avant de permettre le clic
        accessibleDayId = findAccessibleDay();
        if (accessibleDayId == -1) {
            Gdx.app.log("AdventCalendarScreen", "Star clicked but no accessible day found - blocking click");
            return;
        }
        
        // Si une conversation est déjà en cours, ne pas en lancer une nouvelle
        if (starDialogue != null && starDialogue.isVisible()) {
            return;
        }
        
        // Si une conversation précédente existe mais est terminée, la nettoyer
        if (starDialogue != null && !starDialogue.isVisible()) {
            starDialogue.dispose();
            starDialogue = null;
        }
        
        try {
            // Déterminer quelle conversation afficher selon si help-intro a déjà été jouée
            String sequenceName;
            if (!adventGame.isHelpIntroPlayed()) {
                // Première fois : afficher help-intro (qui s'enchaînera automatiquement avec help)
                sequenceName = "help-intro";
                // Marquer help-intro comme jouée
                adventGame.setHelpIntroPlayed(true);
                Gdx.app.log("AdventCalendarScreen", "Star clicked - launching help-intro (first time)");
            } else {
                // Déjà jouée : afficher directement help
                sequenceName = "help";
                Gdx.app.log("AdventCalendarScreen", "Star clicked - launching help");
            }
            
            starDialogue = new DialogueManager("conversations/star.json", sequenceName, viewport);
            
            // Configurer le callback pour les questions détectées
            starDialogue.setQuestionCallback((questionName) -> {
                Gdx.app.log("AdventCalendarScreen", "Question callback called with: " + questionName);
                if ("cheat".equals(questionName)) {
                    Gdx.app.log("AdventCalendarScreen", "Cheat question detected, calling showHelpIcons()");
                    showHelpIcons();
                    Gdx.app.log("AdventCalendarScreen", "After showHelpIcons() - showHelpIcons=" + showHelpIcons + ", alpha=" + helpIconsAlpha);
                } else {
                    Gdx.app.log("AdventCalendarScreen", "Question name does not match 'cheat': " + questionName);
                }
            });
            
            // Configurer le callback pour nettoyer la conversation après la fin (mais garder l'étoile visible)
            starDialogue.setEndCallback(() -> {
                Gdx.app.log("AdventCalendarScreen", "Star conversation finished - keeping star visible");
                // L'étoile reste visible en permanence, on nettoie juste le dialogue
                if (starDialogue != null) {
                    starDialogue.dispose();
                    starDialogue = null;
                }
            });
            
            // Afficher immédiatement la conversation
            starDialogue.showImmediately();
        } catch (Exception e) {
            Gdx.app.error("AdventCalendarScreen", "Erreur lors de l'initialisation de la conversation de l'étoile: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * Affiche les icônes d'aide avec fade in
     */
    private void showHelpIcons() {
        if (showHelpIcons) {
            return; // Déjà affichées
        }
        
        showHelpIcons = true;
        helpIconsAlpha = 0.0f;
        helpIconsFadeTimer = 0.0f;
        
        // Calculer les positions des icônes sous la boîte de dialogue
        updateHelpIconsPosition();
        
        Gdx.app.log("AdventCalendarScreen", "Help icons shown for day " + accessibleDayId);
    }
    
    /**
     * Met à jour la position des icônes d'aide sous la boîte de dialogue
     */
    private void updateHelpIconsPosition() {
        if (starDialogue == null || starDialogue.getCurrentDialogueBox() == null) {
            return;
        }
        
        // Obtenir la position de la boîte de dialogue
        Rectangle dialogueBoxBounds = starDialogue.getCurrentDialogueBox().getBounds();
        if (dialogueBoxBounds == null) {
            return;
        }
        
        // Calculer la hauteur des icônes (20% de la hauteur du viewport)
        float iconHeight = viewport.getWorldHeight() * HELP_ICONS_SCALE;
        
        // Calculer la largeur proportionnelle pour chaque icône en respectant leurs proportions originales
        float keyYesWidth = iconHeight;
        float keyNoWidth = iconHeight;
        
        if (keyYesTexture != null) {
            float keyYesAspectRatio = (float) keyYesTexture.getWidth() / (float) keyYesTexture.getHeight();
            keyYesWidth = iconHeight * keyYesAspectRatio;
        }
        
        if (keyNoTexture != null) {
            float keyNoAspectRatio = (float) keyNoTexture.getWidth() / (float) keyNoTexture.getHeight();
            keyNoWidth = iconHeight * keyNoAspectRatio;
        }
        
        // Positionner les icônes sous la boîte de dialogue
        // key-yes à gauche, key-no à droite
        float spacing = Math.max(keyYesWidth, keyNoWidth) * 0.5f; // Espacement entre les icônes
        float totalWidth = keyYesWidth + spacing + keyNoWidth;
        float startX = dialogueBoxBounds.x + (dialogueBoxBounds.width / 2) - (totalWidth / 2);
        float iconY = dialogueBoxBounds.y - 2f*iconHeight/3f + 10f;
        
        if (keyYesTexture != null) {
            keyYesBounds.set(startX, iconY, keyYesWidth, iconHeight);
        }
        if (keyNoTexture != null) {
            keyNoBounds.set(startX + keyYesWidth + spacing, iconY, keyNoWidth, iconHeight);
        }
    }
    
    /**
     * Gère le clic sur une icône d'aide
     * @param isYes true pour key-yes, false pour key-no
     */
    private void handleHelpIconClick(boolean isYes) {
        if (accessibleDayId == -1) {
            return;
        }
        
        if (isYes) {
            // Clic sur key-yes : mettre le score à 100
            playSound(winSound);
            adventGame.setScore(accessibleDayId, 100);
            Gdx.app.log("AdventCalendarScreen", "Help accepted - score set to 100 for day " + accessibleDayId);
            
            // Si c'est le jour 24, activer le flag pour déclencher l'outro
            if (accessibleDayId == 24) {
                adventGame.setJustWonDay24();
                Gdx.app.log("AdventCalendarScreen", "Jour 24 résolu par la fée star - flag justWonDay24 activé");
                
                // Initialiser l'outro immédiatement si on est déjà sur l'écran et qu'il n'a pas encore été initialisé
                if (!outroStarted && !outroShown) {
                    initializeOutro();
                }
            }
        } else {
            // Clic sur key-no : refuser l'aide
            playSound(closeSound);
            Gdx.app.log("AdventCalendarScreen", "Help refused for day " + accessibleDayId);
        }
        
        // Fermer la conversation et masquer les icônes
        hideHelpIcons();
        if (starDialogue != null) {
            starDialogue.dispose();
            starDialogue = null;
        }
        accessibleDayId = -1;
    }
    
    /**
     * Masque les icônes d'aide
     */
    private void hideHelpIcons() {
        showHelpIcons = false;
        helpIconsAlpha = 0.0f;
        helpIconsFadeTimer = 0.0f;
    }

    /**
     * Handle click on specific door with state machine logic
     */
    private void handleDoorClick(int dayId) {
        DoorState state = getDoorState(dayId);
        int score = adventGame.getScore(dayId);
        
        // Vérifier si le jour peut être déverrouillé (vérifie la date ET les conditions)
        boolean canUnlock = adventGame.canUnlock(dayId);
        
        // Vérifier si le jeu précédent est résolu (sauf pour le jour 1)
        boolean canOpen = dayId == 1 || adventGame.getScore(dayId - 1) > 0;
        
        // Debug: Afficher l'état complet de la porte
        Gdx.app.log("AdventCalendarScreen", "Door " + dayId + " clicked - isLocked: " + state.isLocked + 
                   ", isVisited: " + state.isVisited + ", isSliding: " + state.isSliding + 
                   ", slideProgress: " + state.slideProgress + ", score: " + score + 
                   ", canUnlock: " + canUnlock + ", canOpen: " + canOpen + 
                   (dayId > 1 ? ", prevScore: " + adventGame.getScore(dayId - 1) : ""));
        
        // Priorité 1 : Vérifier si la porte peut être déverrouillée (date valide et conditions remplies)
        if (!canUnlock) {
            // Date future ou conditions non remplies : bloquer
            Gdx.app.log("AdventCalendarScreen", "Door " + dayId + " cannot be unlocked (date future or conditions not met) - playing locked sound");
            playSound(lockedSound);
        } else if (!canOpen) {
            // Jeu précédent non résolu : Son de porte fermée
            Gdx.app.log("AdventCalendarScreen", "Door " + dayId + " - previous game not solved (day " + (dayId - 1) + ") - locked sound");
            playSound(lockedSound);
        } else if (!state.isVisited && !state.isSliding) {
            // Porte peut être déverrouillée ET jeu précédent résolu ET jamais visitée : Démarrer l'animation d'ouverture
            // Déverrouiller la porte si elle ne l'est pas encore
            if (state.isLocked && canUnlock) {
                adventGame.unlock(dayId);
                Gdx.app.log("AdventCalendarScreen", "Door " + dayId + " unlocked");
            }
            Gdx.app.log("AdventCalendarScreen", "Starting opening animation for door " + dayId);
            doorSliding.put(dayId, true);
            playSound(openSound);
        } else if (state.isVisited) {
            // Porte visitée : Lancer le jeu (que le score soit 0 ou > 0)
            Gdx.app.log("AdventCalendarScreen", "Door " + dayId + " opened - launching game (score: " + score + ")");
            playSound(enterSound);
            adventGame.launchGame(dayId);
        } else {
            // Debug: État non géré
            Gdx.app.log("AdventCalendarScreen", "Door " + dayId + " click ignored - unhandled state");
        }
    }

    /**
     * Get theme icon texture for a day
     */
    private Texture getThemeIconForDay(int dayId) {
        String cacheKey = String.valueOf(dayId);
        if (themeIconTextures.containsKey(cacheKey)) {
            return themeIconTextures.get(cacheKey);
        }
        
        Theme theme = getThemeForDay(dayId);
        if (theme != null) {
            try {
                String iconPath = theme.getFullImagePath().replace("full", "icon").replace(".jpg", ".png");
                Texture iconTexture = new Texture(Gdx.files.internal(iconPath));
                themeIconTextures.put(cacheKey, iconTexture);
                return iconTexture;
            } catch (Exception e) {
                Gdx.app.error("AdventCalendarScreen", "Failed to load icon for day " + dayId, e);
            }
        }
        
        return null;
    }

    /**
     * Get theme for a specific day
     */
    private Theme getThemeForDay(int dayId) {
        Theme theme = themeManager.getThemeByDay(dayId);
        if (theme == null && themeManager.getThemeCount() > 0) {
            int themeIndex = (dayId - 1) % themeManager.getThemeCount();
            theme = themeManager.getAllThemes().get(themeIndex);
        }
        return theme;
    }

    /**
     * Update door positions based on current foreground scaling
     */
    private void updateDoorPositions() {
        ForegroundDimensions dims = calculateForegroundDimensions();
        
        for (DoorPosition doorPos : originalDoorPositions) {
            float doorX = dims.x + (doorPos.originalX * dims.width);
            float doorY = dims.y + (doorPos.originalY * dims.height);
            float doorWidth = doorPos.originalWidth * dims.width;
            float doorHeight = doorPos.originalHeight * dims.height;
            
            Rectangle doorRect = boxes.get(doorPos.dayId);
            if (doorRect != null) {
                doorRect.set(doorX, doorY, doorWidth, doorHeight);
            }
        }
        
        // Mettre à jour aussi la position de l'étoile
        updateStarPosition();
    }

    /**
     * Constrain camera X position within foreground bounds
     */
    private float constrainCameraX(float newCameraX) {
        ForegroundDimensions dims = calculateForegroundDimensions();
        float halfViewport = viewport.getWorldWidth() / 2;
        
        if (dims.width <= viewport.getWorldWidth()) {
            return dims.x + dims.width / 2;
        }
        
        float minX = dims.x + halfViewport;
        float maxX = dims.x + dims.width - halfViewport;
        return Math.max(minX, Math.min(maxX, newCameraX));
    }

    /**
     * Safely play a sound with configured volume
     */
    private void playSound(Sound sound) {
        if (sound != null) {
            float volume = Config.getInstance().getSfxVolume();
            sound.play(volume);
        }
    }

    /**
     * Load texture with fallback
     */
    private Texture loadTextureSafe(String path) {
        try {
            return new Texture(Gdx.files.internal(path));
        } catch (Exception e) {
            Gdx.app.error("AdventCalendarScreen", "Failed to load texture: " + path, e);
            return createFallbackTexture();
        }
    }

    /**
     * Create fallback texture for failed loads
     */
    private Texture createFallbackTexture() {
        Pixmap pixmap = new Pixmap(FALLBACK_TEXTURE_SIZE, FALLBACK_TEXTURE_SIZE, Pixmap.Format.RGBA8888);
        pixmap.setColor(1, 0, 0, 1);
        pixmap.fill();
        Texture texture = new Texture(pixmap);
        pixmap.dispose();
        return texture;
    }

    /**
     * Load sound with error handling
     */
    private Sound loadSoundSafe(String path) {
        try {
            return Gdx.audio.newSound(Gdx.files.internal(path));
        } catch (Exception e) {
            Gdx.app.error("AdventCalendarScreen", "Failed to load sound: " + path, e);
            return null;
        }
    }

    @Override
    public void resize(int width, int height) {
        float currentCameraX = camera.position.x;
        this.viewport = ViewportManager.updateViewportWithReconfiguration(viewport, width, height);
        camera.position.x = constrainCameraX(currentCameraX);
        camera.update();
        updateDoorPositions();
    }

    @Override
    public void dispose() {
        // Dispose intro dialogue
        if (introDialogue != null) {
            introDialogue.dispose();
            introDialogue = null;
        }
        
        // Dispose outro dialogue
        if (outroDialogue != null) {
            outroDialogue.dispose();
            outroDialogue = null;
        }
        
        // Dispose star dialogue
        if (starDialogue != null) {
            starDialogue.dispose();
            starDialogue = null;
        }
        
        // Dispose star texture
        if (starTexture != null) {
            starTexture.dispose();
            starTexture = null;
        }
        
        // Dispose core components
        batch.dispose();
        font.dispose();
        foregroundTexture.dispose();
        shadowTexture.dispose();
        if (ketchupTexture != null) {
            ketchupTexture.dispose();
        }

        // Dispose sounds
        if (lockedSound != null) lockedSound.dispose();
        if (openSound != null) openSound.dispose();
        if (enterSound != null) enterSound.dispose();

        // Dispose door textures
        for (Texture texture : doorTextures.values()) {
            texture.dispose();
        }

        // Dispose theme icon textures
        for (Texture texture : themeIconTextures.values()) {
            texture.dispose();
        }
    }

    @Override 
    public void show() {
        Gdx.app.log("AdventCalendarScreen", "Screen shown");
        // Debug: Afficher l'état du jour 3
        int score3 = adventGame.getScore(3);
        boolean visited3 = adventGame.isVisited(3);
        Gdx.app.log("AdventCalendarScreen", "Jour 3 au retour: score=" + score3 + ", isVisited=" + visited3);
        
        // Vérifier si on doit jouer l'outro (victoire récente du jour 24)
        if (adventGame.hasJustWonDay24() && !outroStarted) {
            Gdx.app.log("AdventCalendarScreen", "Victoire récente du jour 24 détectée, initialisation de l'outro");
            initializeOutro();
        }
        
        // Activer l'input processor pour la navigation par glisser-déposer
        if (inputProcessor != null) {
            Gdx.input.setInputProcessor(inputProcessor);
        }
    }
    @Override 
    public void hide() {
        // Désactiver l'input processor quand l'écran devient inactif
        Gdx.input.setInputProcessor(null);
    }
    @Override public void pause() {}
    @Override public void resume() {}
}