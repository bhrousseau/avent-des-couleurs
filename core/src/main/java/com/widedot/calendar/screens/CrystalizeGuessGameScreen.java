package com.widedot.calendar.screens;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.widedot.calendar.ui.TopInputBar;
import com.widedot.calendar.ui.DialogueManager;
import com.widedot.calendar.platform.PlatformRegistry;
import com.widedot.calendar.utils.AnswerMatcher;
import com.widedot.calendar.utils.GwtCompatibleFormatter;
import com.widedot.calendar.utils.CarlitoFontManager;
import com.widedot.calendar.AdventCalendarGame;
import com.widedot.calendar.data.Theme;
import com.widedot.calendar.config.Config;
import com.widedot.calendar.display.DisplayConfig;
import com.widedot.calendar.shaders.CrystallizeShader;
import com.widedot.calendar.debug.CrystallizeDebugManager;
import com.widedot.calendar.config.DayMappingManager;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;

/**
 * Jeu de devinette d'image avec effet de cristallisation
 * L'image est masquée par un filtre "crystalize" qui se réduit à chaque tentative
 */
public class CrystalizeGuessGameScreen extends GameScreen {
    private static final float EPSILON = 0.001f;
    // Input processor pour les clics et raccourcis clavier
    private InputAdapter inputProcessor;
    
    // UI
    private final GlyphLayout layout;
    private final Rectangle closeButton;
    private final Rectangle replayButton; // Bouton replay pour phase finale
    private final Rectangle infoButton;
    private Color backgroundColor;
    private boolean isTestMode;
    private final Texture whiteTexture;
    private Texture closeButtonTexture;
    private Texture replayButtonTexture;
    private Texture infoButtonTexture;
    private Texture helpImageTexture;
    private boolean showInfoPanel;
    
    // Transition pour le replay
    private boolean isReplayTransitioning = false; // Flag pour indiquer qu'une transition de replay est en cours
    private float replayTransitionTimer = 0f; // Timer pour la transition fade-out/fade-in
    private static final float REPLAY_TRANSITION_DURATION = 1.0f; // Durée totale de la transition (0.5s fade-out + 0.5s fade-in)
    
    // Nouveau système d'input
    private Stage inputStage;
    private Skin inputSkin;
    private TopInputBar inputBar;
    private Table rootTable;
    private boolean inputBarVisible = true;
    
    // Game data
    private int maxAttempts;
    private int currentAttempt;
    private int initialCrystalSize;
    private boolean gameWon;
    private boolean gameFinished;
    private boolean wasAlreadyWon = false; // Flag pour savoir si le jeu était déjà gagné au démarrage
    private Theme theme;
    
    // Input system avec support des questions et réponses alternatives
    private String correctAnswer;
    private String[] alternateResponses;
    private String questionText;
    private int wrongAnswers;
    private boolean hasUsedHelp;
    
    // Image textures
    private Texture originalImageTexture;
    private Texture currentCrystalizedTexture; // Texture actuellement affichée
    
    // Shader et rendu
    private CrystallizeShader crystallizeShader;
    private FrameBuffer currentFrameBuffer; // FrameBuffer pour la texture shader
    
    // Système de debug
    private CrystallizeDebugManager debugManager;
    
    // Dialogue system
    private DialogueManager dialogueManager;
    private ObjectMap<String, Object> gameParameters;
    private String gameReference;
    
    // Animation
    private boolean isAnimating;
    private float animationTime;
    private float animationDuration = 1.5f; // Durée de l'animation en secondes
    private int startCrystalSize;
    private int endCrystalSize;
    private Texture animatedTexture;
    
    // Paramètres du shader (fidèles à JHLabs)
    private float currentCrystalSize;
    private float currentRandomness = 0.0f;  // Par défaut dans JHLabs
    private float currentEdgeThickness = 0.4f;  // Par défaut dans JHLabs
    private float currentStretch = 1.0f;  // Par défaut dans JHLabs
    private boolean currentFadeEdges = false;  // Par défaut dans JHLabs
    private float currentEdgeColorR = 0.0f;
    private float currentEdgeColorG = 0.0f;
    private float currentEdgeColorB = 0.0f;
    private float currentEdgeColorA = 1.0f;
    
    
    
    // Background avec HSL (mêmes unités que SlidingPuzzle)
    private Texture backgroundTexture;
    private float backgroundHue = 0f;        // 0-360
    private float backgroundSaturation = 0f; // 0-100
    private float backgroundLightness = 0f;  // -100 à +100
    private float currentBgWidth;
    private float currentBgHeight;
    private float currentBgX;
    private float currentBgY;
    private float currentScaleX;
    private float currentScaleY;
    
    // Fade des boutons et du fond
    private boolean isButtonsFading = false;
    private float buttonsFadeTimer = 0f;
    private static final float BUTTONS_FADE_DURATION = 2f;
    
    // Phase finale (tableau complètement révélé)
    private boolean isFinalPhase = false;
    private float finalButtonsFadeInTimer = 0f;
    private static final float FINAL_BUTTONS_FADE_IN_DURATION = 1.5f;
    
    // Sons
    private Sound winSound;
    private Sound wrongSound;
    private Sound failedSound;
    
    // Constants
    private static final String WIN_SOUND_PATH = "audio/win.mp3";
    private static final String WRONG_SOUND_PATH = "audio/wrong.mp3";
    private static final String FAILED_SOUND_PATH = "audio/failed.mp3";
    
    /**
     * Constructeur avec paramètres dynamiques
     */
    public CrystalizeGuessGameScreen(int dayId, Game game, Theme theme, ObjectMap<String, Object> parameters) {
        super(dayId, game);
        
        this.theme = theme;
        this.gameParameters = parameters; // Stocker les paramètres pour le debug
        
        // Obtenir la référence du jeu pour la sauvegarde
        this.gameReference = DayMappingManager.getInstance().getGameReferenceForDay(dayId);
        
        // Initialiser les paramètres avec des valeurs par défaut
        this.maxAttempts = 5;
        this.initialCrystalSize = 150; // Plus gros pour rendre le jeu plus difficile
        this.backgroundColor = new Color(0, 0, 0, 1);
        
        // Vérifier si on est en mode test
        this.isTestMode = Config.getInstance().isTestModeEnabled();
        Gdx.app.log("CrystalizeGuessGameScreen", "Mode test CrystalizeGuess: " + isTestMode);
        
        // Appliquer les paramètres spécifiques s'ils existent
        if (parameters != null) {
            if (parameters.containsKey("maxAttempts")) {
                this.maxAttempts = ((Number) parameters.get("maxAttempts")).intValue();
            }
            if (parameters.containsKey("initialCrystalSize")) {
                this.initialCrystalSize = ((Number) parameters.get("initialCrystalSize")).intValue();
            }
            if (parameters.containsKey("bgColor")) {
                String bgColor = (String) parameters.get("bgColor");
                this.backgroundColor = parseColor(bgColor);
            }
            
            // Charger les paramètres du shader
            if (parameters.containsKey("randomness")) {
                this.currentRandomness = ((Number) parameters.get("randomness")).floatValue();
            }
            if (parameters.containsKey("edgeThickness")) {
                this.currentEdgeThickness = ((Number) parameters.get("edgeThickness")).floatValue();
            }
            if (parameters.containsKey("stretch")) {
                this.currentStretch = ((Number) parameters.get("stretch")).floatValue();
            }
            if (parameters.containsKey("fadeEdges")) {
                this.currentFadeEdges = (Boolean) parameters.get("fadeEdges");
            }
            if (parameters.containsKey("edgeColor")) {
                String edgeColorStr = (String) parameters.get("edgeColor");
                parseEdgeColorFromString(edgeColorStr);
            }
            
            // Charger les paramètres HSL du background (mêmes unités que SlidingPuzzle)
            if (parameters.containsKey("bgHue")) {
                this.backgroundHue = Math.max(0, Math.min(360, ((Number) parameters.get("bgHue")).floatValue()));
            }
            if (parameters.containsKey("bgSaturation")) {
                this.backgroundSaturation = Math.max(0, Math.min(100, ((Number) parameters.get("bgSaturation")).floatValue()));
            }
            if (parameters.containsKey("bgLightness")) {
                this.backgroundLightness = Math.max(-100, Math.min(100, ((Number) parameters.get("bgLightness")).floatValue()));
            }
            
            Gdx.app.log("CrystalizeGuessGameScreen", "Paramètres du shader chargés:");
            Gdx.app.log("CrystalizeGuessGameScreen", "  - Randomness: " + currentRandomness);
            Gdx.app.log("CrystalizeGuessGameScreen", "  - EdgeThickness: " + currentEdgeThickness);
            Gdx.app.log("CrystalizeGuessGameScreen", "  - Stretch: " + currentStretch);
            Gdx.app.log("CrystalizeGuessGameScreen", "  - FadeEdges: " + currentFadeEdges);
            Gdx.app.log("CrystalizeGuessGameScreen", "  - EdgeColor: R=" + currentEdgeColorR + " G=" + currentEdgeColorG + " B=" + currentEdgeColorB + " A=" + currentEdgeColorA);
            Gdx.app.log("CrystalizeGuessGameScreen", "  - Background HSL: H=" + backgroundHue + " S=" + backgroundSaturation + " L=" + backgroundLightness);
        }
        
        // Charger la texture du background
        Gdx.app.log("CrystalizeGuessGameScreen", "Chargement du background...");
        try {
            this.backgroundTexture = new Texture(Gdx.files.internal("images/games/cgg/background-0.png"));
            Gdx.app.log("CrystalizeGuessGameScreen", "Background chargé.");
        } catch (Exception e) {
            Gdx.app.error("CrystalizeGuessGameScreen", "Erreur lors du chargement du background: " + e.getMessage());
            this.backgroundTexture = null;
        }
        
        // Initialiser les éléments UI
        CarlitoFontManager.initialize();
        this.layout = new GlyphLayout();
        
        this.closeButton = new Rectangle(0, 0, 100, 100);
        this.replayButton = new Rectangle(0, 0, 100, 100);
        this.infoButton = new Rectangle(0, 0, 100, 100);
        
        // Créer texture blanche
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(1, 1, 1, 1);
        pixmap.fill();
        this.whiteTexture = new Texture(pixmap);
        pixmap.dispose();
        
        // Charger les textures des boutons
        try {
            this.closeButtonTexture = new Texture(Gdx.files.internal("images/ui/close.png"));
        } catch (Exception e) {
            Gdx.app.error("CrystalizeGuessGameScreen", "Erreur lors du chargement du bouton close: " + e.getMessage());
            this.closeButtonTexture = null;
        }
        
        try {
            this.replayButtonTexture = new Texture(Gdx.files.internal("images/ui/replay.png"));
        } catch (Exception e) {
            Gdx.app.error("CrystalizeGuessGameScreen", "Erreur lors du chargement du bouton replay: " + e.getMessage());
            this.replayButtonTexture = null;
        }
        
        try {
            this.infoButtonTexture = new Texture(Gdx.files.internal("images/ui/help.png"));
        } catch (Exception e) {
            Gdx.app.error("CrystalizeGuessGameScreen", "Erreur lors du chargement du bouton info: " + e.getMessage());
            this.infoButtonTexture = null;
        }
        
        // Charger les sons
        loadSounds();
        
        // Charger l'image d'aide
        loadHelpImage();
        
        // Initialiser l'état du jeu
        this.currentAttempt = 0;
        this.gameWon = false;
        this.gameFinished = false;
        this.showInfoPanel = false;
        
        // Charger les données de question/réponse depuis theme_questions.json
        loadThemeQuestionData();
        
        // Initialiser le système de dialogue
        // DialogueManager sera créé dans initializeGame si le thème a une conversation
        
        // Logs d'entrée du jeu avec informations sur la question/réponse
        Gdx.app.log("CrystalizeGuessGameScreen", "========================================");
        Gdx.app.log("CrystalizeGuessGameScreen", "DÉMARRAGE DU JEU CRYSTALIZE - Jour " + dayId);
        Gdx.app.log("CrystalizeGuessGameScreen", "========================================");
        Gdx.app.log("CrystalizeGuessGameScreen", "Thème: " + theme.getName());
        Gdx.app.log("CrystalizeGuessGameScreen", "Titre: " + theme.getTitle());
        Gdx.app.log("CrystalizeGuessGameScreen", "Artiste: " + theme.getArtist());
        Gdx.app.log("CrystalizeGuessGameScreen", "Année: " + theme.getYear());
        Gdx.app.log("CrystalizeGuessGameScreen", "Question: " + questionText);
        Gdx.app.log("CrystalizeGuessGameScreen", "Réponse correcte: " + correctAnswer);
        if (alternateResponses != null && alternateResponses.length > 0) {
            Gdx.app.log("CrystalizeGuessGameScreen", "Réponses alternatives (" + alternateResponses.length + "):");
            for (int i = 0; i < alternateResponses.length; i++) {
                Gdx.app.log("CrystalizeGuessGameScreen", "  [" + (i+1) + "] " + alternateResponses[i]);
            }
        } else {
            Gdx.app.log("CrystalizeGuessGameScreen", "Note: Aucune réponse alternative définie");
        }
        
        // Test du système de matching (exemples)
        Gdx.app.log("CrystalizeGuessGameScreen", "Tests du système de matching:");
        Gdx.app.log("CrystalizeGuessGameScreen", "  'Vincent Van Gogh' vs 'vincent van gogh' -> " + AnswerMatcher.isSimilar("Vincent Van Gogh", "vincent van gogh"));
        Gdx.app.log("CrystalizeGuessGameScreen", "  'La Nuit étoilée' vs 'la nuit etoilee' -> " + AnswerMatcher.isSimilar("La Nuit étoilée", "la nuit etoilee"));
        Gdx.app.log("CrystalizeGuessGameScreen", "  'Pablo Picasso' vs 'picasso' -> " + AnswerMatcher.isSimilar("Pablo Picasso", "picasso"));
        Gdx.app.log("CrystalizeGuessGameScreen", "  'Mona Lisa' vs 'mona lisa' -> " + AnswerMatcher.isSimilar("Mona Lisa", "mona lisa"));
        Gdx.app.log("CrystalizeGuessGameScreen", "  'Leonardo da Vinci' vs 'leonardo da vinci' -> " + AnswerMatcher.isSimilar("Leonardo da Vinci", "leonardo da vinci"));
        Gdx.app.log("CrystalizeGuessGameScreen", "========================================");
        
        // Initialiser le nouveau système d'input
        initializeInputSystem();
        
        // Initialiser la taille de cristal actuelle
        this.currentCrystalSize = initialCrystalSize;
        
        // Créer l'input processor
        createInputProcessor();
        
        // Initialiser le système de debug
        initializeDebugManager();
        
        // Mettre à jour les positions des boutons
        updateButtonPositions();
        
        // Le shader sera initialisé plus tard quand le viewport sera prêt
        
        Gdx.app.log("CrystalizeGuessGameScreen", "Constructeur CrystalizeGuessGameScreen terminé");
    }
    
    /**
     * Initialise le nouveau système d'input avec TopInputBar
     */
    private void initializeInputSystem() {
        // Créer le stage pour l'input
        inputStage = new Stage(viewport);
        inputSkin = createBasicSkin();
        
        // Créer la table racine
        rootTable = new Table();
        rootTable.setFillParent(true);
        inputStage.addActor(rootTable);
        
        // Créer la barre d'input
        inputBar = new TopInputBar(inputSkin);
        inputBar.setListener(new TopInputBar.Listener() {
            @Override
            public void onSubmit(String text) {
                handleUserInput(text);
            }
        });
        
        // Ajouter la barre d'input en haut avec padding à droite pour éviter les boutons
        // Les boutons sont à viewportWidth - 30 - 100 = viewportWidth - 130, on laisse 160px à droite
        rootTable.add(inputBar).expandX().fillX().padRight(160).padLeft(0).height(120).colspan(1).row();
        rootTable.add().expand().fill();
        
        // Utiliser la question du thème comme placeholder
        inputBar.setPlaceholderText(questionText != null ? questionText : "Donner le nom de ce tableau ...");
        
        Gdx.app.log("CrystalizeGuessGameScreen", "Système d'input initialisé");
    }
    
    /**
     * Charge les données de question/réponse depuis theme_questions.json
     */
    private void loadThemeQuestionData() {
        // Valeurs par défaut
        this.correctAnswer = theme.getTitle();
        this.alternateResponses = new String[0];
        this.questionText = "Donner le nom de ce tableau ...";
        this.wrongAnswers = 0;
        this.hasUsedHelp = false;
        
        try {
            // Charger le fichier JSON
            JsonReader jsonReader = new JsonReader();
            JsonValue root = jsonReader.parse(Gdx.files.internal("theme_questions.json"));
            
            if (root == null) {
                Gdx.app.log("CrystalizeGuessGameScreen", "Fichier theme_questions.json non trouvé, utilisation des valeurs par défaut");
                return;
            }
            
            // Récupérer les données du thème
            JsonValue themeQuestions = root.get("themeQuestions");
            if (themeQuestions != null) {
                JsonValue themeData = themeQuestions.get(theme.getName());
                if (themeData != null) {
                    // Charger la question
                    if (themeData.has("question")) {
                        this.questionText = themeData.getString("question");
                    }
                    
                    // Charger la réponse correcte
                    if (themeData.has("answer")) {
                        this.correctAnswer = themeData.getString("answer");
                    }
                    
                    // Charger les réponses alternatives
                    if (themeData.has("alternatives")) {
                        JsonValue alternatives = themeData.get("alternatives");
                        Array<String> alternativesList = new Array<>();
                        for (JsonValue alt : alternatives) {
                            alternativesList.add(alt.asString());
                        }
                        this.alternateResponses = alternativesList.toArray(String.class);
                    }
                    
                    Gdx.app.log("CrystalizeGuessGameScreen", "Données de thème chargées depuis theme_questions.json");
                } else {
                    Gdx.app.log("CrystalizeGuessGameScreen", "Thème '" + theme.getName() + "' non trouvé dans theme_questions.json");
                }
            }
        } catch (Exception e) {
            Gdx.app.error("CrystalizeGuessGameScreen", "Erreur lors du chargement de theme_questions.json: " + e.getMessage());
        }
    }
    
    /**
     * Crée un skin basique avec les styles nécessaires
     */
    private Skin createBasicSkin() {
        Skin basicSkin = new Skin();
        com.badlogic.gdx.scenes.scene2d.ui.TextField.TextFieldStyle textFieldStyle = 
            new com.badlogic.gdx.scenes.scene2d.ui.TextField.TextFieldStyle();
        CarlitoFontManager.initialize();
        textFieldStyle.font = CarlitoFontManager.getFont();
        textFieldStyle.fontColor = Color.WHITE;
        basicSkin.add("default", textFieldStyle);
        
        Gdx.app.log("CrystalizeGuessGameScreen", "Skin basique créé avec succès");
        return basicSkin;
    }
    
    /**
     * Vérifie si une réponse est correcte (réponse principale ou alternative)
     * Utilise un matching intelligent avec tolérance aux fautes
     */
    private boolean checkAnswer(String userAnswer) {
        // Créer un tableau avec toutes les réponses acceptables
        String[] allAnswers = new String[1 + (alternateResponses != null ? alternateResponses.length : 0)];
        allAnswers[0] = correctAnswer;
        
        if (alternateResponses != null) {
            System.arraycopy(alternateResponses, 0, allAnswers, 1, alternateResponses.length);
        }
        
        // Utiliser le matching intelligent
        boolean isMatch = AnswerMatcher.matchesAny(userAnswer, allAnswers);
        
        // Les logs détaillés sont maintenant dans AnswerMatcher.matchesAny()
        if (isMatch) {
            Gdx.app.log("CrystalizeGuessGameScreen", "Réponse acceptée: '" + userAnswer + "'");
        } else {
            Gdx.app.log("CrystalizeGuessGameScreen", "Réponse rejetée: '" + userAnswer + "'");
        }
        
        return isMatch;
    }
    
    /**
     * Gère la soumission de l'input utilisateur
     */
    private void handleUserInput(String text) {
        if (gameFinished || text.trim().isEmpty()) return;
        
        // Vérifier si la réponse est correcte (réponse principale ou alternatives)
        boolean isCorrect = checkAnswer(text.trim());
        
        if (isCorrect) {
            // Effacer le champ de saisie
            inputBar.clear();
            
            // Masquer le champ de saisie immédiatement
            inputBarVisible = false;
            
            // Réponse correcte - gagner le jeu
            gameWon = true;
            gameFinished = true;
            
            // Démarrer le fondu des boutons et du fond
            isButtonsFading = true;
            buttonsFadeTimer = 0f;
            
            if (winSound != null) {
                winSound.play(Config.getInstance().getSfxVolume());
            }
            
            // Enregistrer le score
            int finalScore = calculateScore();
            if (game instanceof AdventCalendarGame) {
                AdventCalendarGame adventGame = (AdventCalendarGame) game;
                adventGame.setScore(dayId, finalScore);
                // Ne pas modifier isVisited si le jeu était déjà gagné (replay)
                if (!wasAlreadyWon) {
                    adventGame.setVisited(dayId, true);
                }
                // Activer le flag pour l'outro si c'est le jour 24 (même en replay)
                if (dayId == 24) {
                    adventGame.setJustWonDay24();
                }
            }
            
            // Démarrer l'animation de révélation finale
            startFinalRevealAnimation();
        } else {
            // Réponse incorrecte
            wrongAnswers++;
            
            if (wrongSound != null) {
                wrongSound.play(Config.getInstance().getSfxVolume());
            }
            
            // Si 5 mauvaises réponses, améliorer l'image
            if (wrongAnswers >= 5 && !hasUsedHelp) {
                hasUsedHelp = true;
                improveImage();
            }
        }
    }
    
    @Override
    protected Theme loadTheme(int day) {
        Gdx.app.log("CrystalizeGuessGameScreen", "Chargement de la texture pour le jour " + day);
        
        String fullImagePath = theme.getFullImagePath();
        if (fullImagePath == null || fullImagePath.isEmpty()) {
            throw new IllegalStateException("Le chemin d'image du thème est invalide");
        }
        
        try {
            // Charger l'image originale
            originalImageTexture = new Texture(Gdx.files.internal(fullImagePath));
            
            // Initialiser avec l'image la plus cristallisée
            initializeGameWithCrystalizedImage(fullImagePath);
            
        } catch (Exception e) {
            Gdx.app.error("CrystalizeGuessGameScreen", "Erreur lors du chargement de la texture: " + e.getMessage());
            // Stack trace logged automatically
            throw new IllegalStateException("Erreur lors du chargement de la texture", e);
        }
        
        return theme;
    }
    
    /**
     * Initialise le système de debug
     */
    private void initializeDebugManager() {
        debugManager = new CrystallizeDebugManager();
        debugManager.setTestMode(isTestMode);
        debugManager.setChangeCallback(new CrystallizeDebugManager.DebugChangeCallback() {
            @Override
            public void onDebugParameterChanged() {
                applyDebugShader();
            }
        });
        
        // Définir la référence du jeu pour la sauvegarde
        debugManager.setCurrentGameReference(gameReference);
        
        // Initialiser le debug avec les paramètres du jeu
        debugManager.initializeFromGameParameters(gameParameters);
    }
    
    /**
     * Initialise le shader de cristallisation
     */
    private void initializeCrystallizeShader() {
        Gdx.app.log("CrystalizeGuessGameScreen", "Initialisation du shader de cristallisation");
        
        try {
            // Créer le shader
            crystallizeShader = new CrystallizeShader();
            Gdx.app.log("CrystalizeGuessGameScreen", "Shader de cristallisation initialisé avec succès");
            
        } catch (Exception e) {
            Gdx.app.error("CrystalizeGuessGameScreen", "Erreur lors de l'initialisation du shader: " + e.getMessage());
            // Stack trace logged automatically
        }
    }
    
    
    /**
     * Initialise le jeu avec l'image la plus cristallisée
     */
    private void initializeGameWithCrystalizedImage(String imagePath) {
        Gdx.app.log("CrystalizeGuessGameScreen", "=== INITIALISATION du jeu avec image cristallisée ===");
        
        try {
            Gdx.app.log("CrystalizeGuessGameScreen", "Chargement de l'image: " + imagePath);
            
            // Appliquer le shader le plus fort (tentative 0) seulement si le shader est initialisé
            if (crystallizeShader != null) {
                Gdx.app.log("CrystalizeGuessGameScreen", "Application du shader initial (cristallisation maximale)...");
                currentCrystalizedTexture = applyCrystallizeShader(originalImageTexture, initialCrystalSize);
                Gdx.app.log("CrystalizeGuessGameScreen", "Shader appliqué avec succès");
            } else {
                Gdx.app.log("CrystalizeGuessGameScreen", "Shader pas encore initialisé, utilisation de l'image originale");
                currentCrystalizedTexture = originalImageTexture;
            }
            
            Gdx.app.log("CrystalizeGuessGameScreen", "=== INITIALISATION TERMINÉE ===");
            
        } catch (Exception e) {
            Gdx.app.error("CrystalizeGuessGameScreen", "=== ERREUR INITIALISATION ===");
            Gdx.app.error("CrystalizeGuessGameScreen", "Erreur lors de l'initialisation: " + e.getMessage());
            // Stack trace logged automatically
            
            // En cas d'erreur, utiliser l'image originale
            Gdx.app.log("CrystalizeGuessGameScreen", "Utilisation de l'image originale comme fallback");
            currentCrystalizedTexture = originalImageTexture;
        }
    }
    
    /**
     * Applique l'effet de cristallisation avec le shader
     */
    private Texture applyCrystallizeShader(Texture sourceTexture, float crystalSize) {
        
        if (crystalSize <= 1 || crystallizeShader == null) {
            Gdx.app.log("CrystalizeGuessGameScreen", "CrystalSize <= 1 ou shader non initialisé, retour de l'image originale");
            return sourceTexture;
        }
        
        try {
            return renderWithShader(sourceTexture, crystalSize);
        } catch (Exception e) {
            Gdx.app.error("CrystalizeGuessGameScreen", "ERREUR dans applyCrystallizeShader: " + e.getMessage());
            // Stack trace logged automatically
            return sourceTexture;
        }
    }
    
    /**
     * Effectue le rendu avec le shader de cristallisation
     * Retourne une copie de la texture avec le shader appliqué
     */
    private Texture renderWithShader(Texture sourceTexture, float crystalSize) {
        // Utiliser les dimensions RÉELLES de la texture source (pas les dimensions d'affichage)
        // pour que animatedTexture ait les mêmes dimensions que originalImageTexture
        int renderWidth = sourceTexture.getWidth();
        int renderHeight = sourceTexture.getHeight();

        FrameBuffer tempFrameBuffer = new FrameBuffer(com.badlogic.gdx.graphics.Pixmap.Format.RGBA8888, renderWidth, renderHeight, false);

        // -- Sauvegarde de l'état du batch
        final com.badlogic.gdx.graphics.glutils.ShaderProgram prevShader = batch.getShader();
        final com.badlogic.gdx.math.Matrix4 prevProj = new com.badlogic.gdx.math.Matrix4(batch.getProjectionMatrix());
        final com.badlogic.gdx.math.Matrix4 prevTrans = new com.badlogic.gdx.math.Matrix4(batch.getTransformMatrix());

        // -- Projection "pixel-perfect" pour le FBO
        com.badlogic.gdx.math.Matrix4 fboProj = new com.badlogic.gdx.math.Matrix4().setToOrtho2D(0, 0, renderWidth, renderHeight);

        tempFrameBuffer.begin();
        Gdx.gl.glClearColor(0f, 0f, 0f, 0f);
        Gdx.gl.glClear(com.badlogic.gdx.graphics.GL20.GL_COLOR_BUFFER_BIT);

        try {
            // Applique la projection FBO
            batch.setProjectionMatrix(fboProj);
            batch.setTransformMatrix(new com.badlogic.gdx.math.Matrix4().idt());

            // Configure + utilise le shader
            batch.setShader(crystallizeShader.getShader());
            batch.begin();

            // Configuration complète du shader (fidèle à JHLabs)
            crystallizeShader.setCrystalSize(crystalSize);
            
            // Utiliser les paramètres de debug si en mode debug, sinon les paramètres normaux
            if (debugManager != null && debugManager.isDebugMode()) {
                debugManager.applyDebugParameters(crystallizeShader, crystalSize);
            } else {
                crystallizeShader.setRandomness(currentRandomness);
                crystallizeShader.setEdgeThickness(currentEdgeThickness);
                crystallizeShader.setStretch(currentStretch);
                crystallizeShader.setEdgeColor(currentEdgeColorR, currentEdgeColorG, currentEdgeColorB, currentEdgeColorA);
                crystallizeShader.setFadeEdges(currentFadeEdges);
            }
            crystallizeShader.setResolution(renderWidth, renderHeight);

            // Dessin dans le FBO avec les dimensions calculées
            batch.draw(sourceTexture, 0, 0, renderWidth, renderHeight);

            batch.end();
        } finally {
            // Restaure l'état du batch
            batch.setShader(prevShader);
            batch.setProjectionMatrix(prevProj);
            batch.setTransformMatrix(prevTrans);
            tempFrameBuffer.end();
            
            // S'assurer que la projection du viewport est correctement restaurée
            // après l'utilisation du shader pour éviter l'étirement du viewport
            if (viewport != null) {
                viewport.apply();
                batch.setProjectionMatrix(viewport.getCamera().combined);
            }
        }

        // Dispose l'ancien framebuffer si existant
        if (currentFrameBuffer != null && currentFrameBuffer != tempFrameBuffer) {
            currentFrameBuffer.dispose();
        }
        
        // Stocker le nouveau framebuffer
        currentFrameBuffer = tempFrameBuffer;
        
        // Retourner la texture du framebuffer (elle reste valide tant que le framebuffer existe)
        Texture resultTexture = tempFrameBuffer.getColorBufferTexture();
        resultTexture.setFilter(com.badlogic.gdx.graphics.Texture.TextureFilter.Nearest, com.badlogic.gdx.graphics.Texture.TextureFilter.Nearest);
        
        return resultTexture;
    }
    
    
    
    
    
    private Color parseColor(String colorStr) {
        try {
            String[] parts = colorStr.split(",");
            if (parts.length == 3) {
                float r = Integer.parseInt(parts[0]) / 255f;
                float g = Integer.parseInt(parts[1]) / 255f;
                float b = Integer.parseInt(parts[2]) / 255f;
                return new Color(r, g, b, 1);
            }
        } catch (NumberFormatException e) {
            Gdx.app.error("CrystalizeGuessGameScreen", "Format de couleur invalide: " + colorStr);
        }
        return new Color(0, 0, 0, 1);
    }
    
    /**
     * Parse une couleur au format "r,g,b,a" et met à jour les paramètres RGBA
     */
    private void parseEdgeColorFromString(String colorStr) {
        try {
            String[] parts = colorStr.split(",");
            if (parts.length == 4) {
                currentEdgeColorR = Float.parseFloat(parts[0]);
                currentEdgeColorG = Float.parseFloat(parts[1]);
                currentEdgeColorB = Float.parseFloat(parts[2]);
                currentEdgeColorA = Float.parseFloat(parts[3]);
            }
        } catch (NumberFormatException e) {
            Gdx.app.error("CrystalizeGuessGameScreen", "Format de couleur invalide: " + colorStr + ", utilisation des valeurs par défaut");
            currentEdgeColorR = 0.0f;
            currentEdgeColorG = 0.0f;
            currentEdgeColorB = 0.0f;
            currentEdgeColorA = 1.0f;
        }
    }
    
    private void loadSounds() {
        try {
            winSound = Gdx.audio.newSound(Gdx.files.internal(WIN_SOUND_PATH));
            wrongSound = Gdx.audio.newSound(Gdx.files.internal(WRONG_SOUND_PATH));
            failedSound = Gdx.audio.newSound(Gdx.files.internal(FAILED_SOUND_PATH));
        } catch (Exception e) {
            Gdx.app.error("CrystalizeGuessGameScreen", "Erreur lors du chargement des sons: " + e.getMessage());
        }
    }
    
    /**
     * Charge l'image d'aide
     */
    private void loadHelpImage() {
        try {
            this.helpImageTexture = new Texture(Gdx.files.internal("images/games/cgg/help_cgg.png"));
            // Appliquer un filtrage Linear pour l'antialiasing
            helpImageTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            Gdx.app.log("CrystalizeGuessGameScreen", "Image d'aide chargée: help_cgg.png");
        } catch (Exception e) {
            Gdx.app.error("CrystalizeGuessGameScreen", "Erreur lors du chargement de l'image d'aide: " + e.getMessage());
            this.helpImageTexture = null;
        }
    }
    
    private void createInputProcessor() {
        inputProcessor = new InputAdapter() {
            @Override
            public boolean touchDown(int screenX, int screenY, int pointer, int button) {
                if (TransitionScreen.isTransitionActive()) {
                    return true;
                }
                
                Vector3 worldCoords = new Vector3(screenX, screenY, 0);
                viewport.unproject(worldCoords);
                handleClick(worldCoords.x, worldCoords.y);
                return true;
            }
            
            @Override
            public boolean keyDown(int keycode) {
                // Alt+R : Résoudre automatiquement le jeu (mode test uniquement)
                if (keycode == Input.Keys.R && isTestMode && !gameFinished && 
                    (Gdx.input.isKeyPressed(Input.Keys.ALT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.ALT_RIGHT))) {
                    solveGame();
                    return true;
                }
                
                // Alt+N : Déclencher la phase de victoire (mode test uniquement)
                if (keycode == Input.Keys.N && isTestMode && !gameFinished && 
                    (Gdx.input.isKeyPressed(Input.Keys.ALT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.ALT_RIGHT))) {
                    triggerVictoryPhase();
                    return true;
                }
                
                // Plus de gestion d'input clavier - géré par TopInputBar
                
                // Déléguer la gestion du debug au debug manager
                if (debugManager.handleKeyDown(keycode)) {
                    return true;
                }
                
                return false;
            }
            
            @Override
            public boolean keyUp(int keycode) {
                // Déléguer la gestion du debug au debug manager
                if (debugManager.handleKeyUp(keycode)) {
                    return true;
                }
                return false;
            }
            
            @Override
            public boolean keyTyped(char character) {
                // Plus de gestion de saisie de texte - géré par TopInputBar
                return false;
            }
        };
    }
    
    @Override
    protected void onScreenActivated() {
        super.onScreenActivated();
        // Utiliser un InputMultiplexer pour gérer à la fois l'input processor et le stage
        com.badlogic.gdx.InputMultiplexer multiplexer = new com.badlogic.gdx.InputMultiplexer();
        multiplexer.addProcessor(inputStage);
        multiplexer.addProcessor(inputProcessor);
        Gdx.input.setInputProcessor(multiplexer);
    }
    
    @Override
    protected void onScreenDeactivated() {
        super.onScreenDeactivated();
        Gdx.input.setInputProcessor(null);
    }
    
    @Override
    protected void initializeGame() {
        Gdx.app.log("CrystalizeGuessGameScreen", "Initialisation du jeu CrystalizeGuess pour le jour " + dayId);
        
        // Vérifier si le jeu a déjà été résolu
        wasAlreadyWon = isGameAlreadyWon();
        if (wasAlreadyWon) {
            Gdx.app.log("CrystalizeGuessGameScreen", "Le jeu du jour " + dayId + " a déjà été résolu, affichage direct du tableau final");
            // Restaurer l'état gagné sans animation
            gameWon = true;
            gameFinished = true;
            currentCrystalSize = 1; // Image complètement révélée
            isButtonsFading = false; // Les boutons ne doivent pas être en train de disparaître
            isFinalPhase = true; // Phase finale activée directement
            finalButtonsFadeInTimer = FINAL_BUTTONS_FADE_IN_DURATION; // Boutons directement visibles
            // Masquer l'input
            inputBarVisible = false;
        }
        
        updateButtonPositions();
        calculateBackgroundDimensions();
        
        // Initialiser le shader maintenant que le viewport est prêt
        initializeCrystallizeShader();
        
        // Appliquer le shader initial après l'initialisation
        if (originalImageTexture != null) {
            if (wasAlreadyWon) {
                // Si déjà gagné, afficher l'image complètement révélée
                Gdx.app.log("CrystalizeGuessGameScreen", "Application du shader final (image révélée) après initialisation...");
                currentCrystalizedTexture = applyCrystallizeShader(originalImageTexture, 1);
            } else {
                Gdx.app.log("CrystalizeGuessGameScreen", "Application du shader initial après initialisation...");
                currentCrystalizedTexture = applyCrystallizeShader(originalImageTexture, initialCrystalSize);
            }
        }
        
        // Le dialogue sera créé quand la phase finale commence (dans updateGame)
        // Sauf si wasAlreadyWon, auquel cas on le crée immédiatement
        if (wasAlreadyWon && theme != null && theme.getConversationPath() != null) {
            String sequenceName = "anecdotes";
            dialogueManager = new DialogueManager(theme.getConversationPath(), sequenceName, viewport);
            dialogueManager.showImmediately();
            // Configurer le handler pour les boutons
            dialogueManager.setButtonClickHandler((x, y) -> {
                return closeButton.contains(x, y) || 
                       (isFinalPhase && replayButton.contains(x, y)) ||
                       (!isFinalPhase && infoButton.contains(x, y));
            });
        }
    }
    
    @Override
    protected void handleInput() {
        // Géré par l'InputProcessor
    }
    
    private void handleClick(float x, float y) {
        // Si le panneau d'aide est visible, n'importe quel clic le ferme
        if (showInfoPanel) {
            showInfoPanel = false;
            return;
        }
        
        // En phase finale, gérer le dialogue en premier (toujours, même si la boîte n'est pas visible)
        if (isFinalPhase) {
            if (dialogueManager != null) {
                // Vérifier si on attend un clic pour charger "anecdotes" après "victory"
                if (dialogueManager.isWaitingForNextSequenceClick() && 
                    "victory".equals(dialogueManager.getCurrentSequenceName())) {
                    // Vérifier si le clic est sur le personnage
                    Rectangle characterBounds = dialogueManager.getCharacterBounds();
                    if (characterBounds != null && characterBounds.contains(x, y)) {
                        Gdx.app.log("CrystalizeGuessGameScreen", "Clic sur le personnage après 'victory' - chargement de 'anecdotes'");
                        // Charger la séquence "anecdotes"
                        dialogueManager.loadSequence("anecdotes");
                        dialogueManager.setWaitingForNextSequenceClick(false);
                        // Réappliquer le handler pour les boutons
                        dialogueManager.setButtonClickHandler((x2, y2) -> {
                            return closeButton.contains(x2, y2) || 
                                   (isFinalPhase && replayButton.contains(x2, y2)) ||
                                   (!isFinalPhase && infoButton.contains(x2, y2));
                        });
                        return; // Le clic a été géré
                    }
                }
                
                // Le dialogue gère les clics (personnage + boîte) et vérifie les boutons via le handler
                if (dialogueManager.handleClick(x, y)) {
                    return; // Le clic a été géré par le dialogue
                }
            }
            
            // Gérer le clic sur le bouton close (retour au calendrier)
            if (closeButton.contains(x, y)) {
                Gdx.app.log("CrystalizeGuessGameScreen", "Bouton Close cliqué");
                returnToMainMenu();
                return;
            }
            
            // Gérer le clic sur le bouton replay (en phase finale)
            if (replayButton.contains(x, y)) {
                Gdx.app.log("CrystalizeGuessGameScreen", "Bouton Replay cliqué - Réinitialisation du jeu");
                resetGameForReplay();
                return;
            }
            
            // Ignorer les clics ailleurs en phase finale
            return;
        }
        
        // Gérer le clic sur le bouton close (en dehors de la phase finale)
        if (closeButton.contains(x, y)) {
            returnToMainMenu();
            return;
        }
        
        // Gérer le clic sur le bouton info (seulement si pas en phase finale)
        if (infoButton.contains(x, y)) {
            showInfoPanel = true;
            return;
        }
        
        // Plus de bouton submit - l'input se fait via la barre d'input
    }
    
    /**
     * Calcule les dimensions et l'échelle du background avec crop pour garder l'aspect ratio
     */
    private void calculateBackgroundDimensions() {
        if (backgroundTexture == null) return;
        
        float screenWidth = DisplayConfig.WORLD_WIDTH;  // Toujours 2048
        float screenHeight = viewport.getWorldHeight(); // Variable selon aspect ratio
        float screenRatio = screenWidth / screenHeight;
        
        float bgRatio = (float)backgroundTexture.getWidth() / backgroundTexture.getHeight();
        
        // Adapter par crop (couvrir tout l'écran, crop le surplus)
        if (screenRatio > bgRatio) {
            // Écran plus large que l'image : fitter en largeur, crop en hauteur
            currentBgWidth = screenWidth;
            currentBgHeight = currentBgWidth / bgRatio;
            currentBgX = 0;
            currentBgY = (screenHeight - currentBgHeight) / 2;
        } else {
            // Écran plus haut que l'image : fitter en hauteur, crop en largeur
            currentBgHeight = screenHeight;
            currentBgWidth = currentBgHeight * bgRatio;
            currentBgX = (screenWidth - currentBgWidth) / 2;
            currentBgY = 0;
        }
        
        currentScaleX = currentBgWidth / backgroundTexture.getWidth();
        currentScaleY = currentBgHeight / backgroundTexture.getHeight();
    }
    
    // Méthode submitAnswer supprimée - remplacée par handleUserInput
    
    private void improveImage() {
        // Améliorer l'image en réduisant le crystal size à 75
        Gdx.app.log("CrystalizeGuessGameScreen", "Amélioration de l'image après 5 mauvaises réponses");
        startCrystalizeAnimation(250);
    }
    
    private void startFinalRevealAnimation() {
        Gdx.app.log("CrystalizeGuessGameScreen", "=== DÉBUT Animation de révélation finale ===");
        Gdx.app.log("CrystalizeGuessGameScreen", "Animation de " + ((int)currentCrystalSize) + " à 1");
        
        isAnimating = true;
        animationTime = 0.0f;
        startCrystalSize = (int) currentCrystalSize;
        endCrystalSize = 1; // Révéler complètement l'image
        
        Gdx.app.log("CrystalizeGuessGameScreen", "isAnimating=" + isAnimating + ", startCrystalSize=" + startCrystalSize + ", endCrystalSize=" + endCrystalSize);
    }
    
    /**
     * Démarre l'animation de cristallisation
     */
    private void startCrystalizeAnimation() {
        startCrystalizeAnimation(endCrystalSize);
    }
    
    /**
     * Démarre l'animation de cristallisation avec une taille cible spécifique
     */
    private void startCrystalizeAnimation(int targetCrystalSize) {
        Gdx.app.log("CrystalizeGuessGameScreen", "=== DÉBUT ANIMATION cristallisation vers " + targetCrystalSize + " ===");
        
        startCrystalSize = (int) currentCrystalSize;
        endCrystalSize = targetCrystalSize;
        
        Gdx.app.log("CrystalizeGuessGameScreen", "Animation de " + startCrystalSize + " à " + endCrystalSize);
        
        // Démarrer l'animation
        isAnimating = true;
        animationTime = 0.0f;
    }
    
    
    private int calculateScore() {
        // Score basé sur le nombre de tentatives
        float efficiency = (float) (maxAttempts - currentAttempt) / maxAttempts;
        return Math.min(100, Math.max(10, (int) (efficiency * 100)));
    }
    
    private void solveGame() {
        Gdx.app.log("CrystalizeGuessGameScreen", "Résolution automatique du jeu CrystalizeGuess (mode test)");
        
        if (game instanceof AdventCalendarGame) {
            AdventCalendarGame adventGame = (AdventCalendarGame) game;
            adventGame.setScore(dayId, 100);
            adventGame.setVisited(dayId, true);
            // Activer le flag pour l'outro si c'est le jour 24
            if (dayId == 24) {
                adventGame.setJustWonDay24();
            }
        }
        
        if (winSound != null) {
            winSound.play(Config.getInstance().getSfxVolume());
        }
        
        returnToMainMenu();
    }
    
    /**
     * Déclenche la phase de victoire (mode test - touche N)
     */
    private void triggerVictoryPhase() {
        Gdx.app.log("CrystalizeGuessGameScreen", "Déclenchement de la phase de victoire (mode test - touche N)");
        
        // Simuler une victoire comme si la bonne réponse venait d'être trouvée
        gameWon = true;
        gameFinished = true;
        
        if (winSound != null) {
            winSound.play(Config.getInstance().getSfxVolume());
        }
        
        // Enregistrer le score seulement si le jeu n'était pas déjà gagné (replay)
        if (!wasAlreadyWon) {
            int finalScore = calculateScore();
            if (game instanceof AdventCalendarGame) {
                AdventCalendarGame adventGame = (AdventCalendarGame) game;
                adventGame.setScore(dayId, finalScore);
                adventGame.setVisited(dayId, true);
                // Activer le flag pour l'outro si c'est le jour 24
                if (dayId == 24) {
                    adventGame.setJustWonDay24();
                }
                Gdx.app.log("CrystalizeGuessGameScreen", "Score enregistré: " + finalScore + " pour le jour " + dayId);
            }
        } else {
            // Même en replay, activer le flag si c'est le jour 24
            if (game instanceof AdventCalendarGame && dayId == 24) {
                AdventCalendarGame adventGame = (AdventCalendarGame) game;
                adventGame.setJustWonDay24();
            }
        }
        
        // Démarrer l'animation de révélation finale
        startFinalRevealAnimation();
    }
    
    /**
     * Réinitialise le jeu pour rejouer sans modifier le flag wasAlreadyWon
     * Cette méthode est appelée quand l'utilisateur clique sur le bouton replay
     * Démarre une transition fade-out/fade-in pour un effet plus doux
     */
    private void resetGameForReplay() {
        Gdx.app.log("CrystalizeGuessGameScreen", "Démarrage de la transition de replay");
        
        // Démarrer la transition
        isReplayTransitioning = true;
        replayTransitionTimer = 0f;
    }
    
    /**
     * Effectue le reset réel du jeu (appelé pendant que l'écran est noir)
     */
    private void performActualReset() {
        Gdx.app.log("CrystalizeGuessGameScreen", "Réinitialisation du jeu pour rejouer (replay)");
        
        // Réinitialiser l'état du jeu (mais pas wasAlreadyWon qui reste true)
        gameWon = false;
        gameFinished = false;
        currentAttempt = 0;
        currentCrystalSize = initialCrystalSize;
        isButtonsFading = false;
        buttonsFadeTimer = 0f;
        isAnimating = false;
        isFinalPhase = false;
        finalButtonsFadeInTimer = 0f;
        wrongAnswers = 0;
        hasUsedHelp = false;
        
        // Réappliquer le shader initial
        if (originalImageTexture != null) {
            Gdx.app.log("CrystalizeGuessGameScreen", "Réapplication du shader initial pour le replay...");
            currentCrystalizedTexture = applyCrystallizeShader(originalImageTexture, initialCrystalSize);
        }
        
        // Réafficher l'input
        inputBarVisible = true;
        if (inputBar != null) {
            inputBar.clear();
        }
        
        Gdx.app.log("CrystalizeGuessGameScreen", "Jeu réinitialisé pour rejouer, wasAlreadyWon reste: " + wasAlreadyWon);
    }
    
    private void updateButtonPositions() {
        float viewportWidth = DisplayConfig.WORLD_WIDTH;
        float viewportHeight = viewport.getWorldHeight();
        
        float baseButtonSize = 100f;
        float marginFromEdge = 30f;
        float spacingBetweenButtons = 30f;
        
        // Bouton close en haut à droite
        float closeButtonX = viewportWidth - marginFromEdge - baseButtonSize;
        float closeButtonY = viewportHeight - marginFromEdge - baseButtonSize;
        
        // Position commune pour replay et info (juste en dessous du close)
        // Le replay est visible en phase finale, l'info en phase normale
        float secondButtonX = closeButtonX;
        float secondButtonY = closeButtonY - baseButtonSize - spacingBetweenButtons;
        
        // Bouton replay au même endroit que l'info (visible seulement en phase finale)
        float replayButtonX = secondButtonX;
        float replayButtonY = secondButtonY;
        
        // Bouton info au même endroit que le replay (visible seulement en phase normale)
        float infoButtonX = secondButtonX;
        float infoButtonY = secondButtonY;
        
        closeButton.setSize(baseButtonSize, baseButtonSize);
        closeButton.setPosition(closeButtonX, closeButtonY);
        
        replayButton.setSize(baseButtonSize, baseButtonSize);
        replayButton.setPosition(replayButtonX, replayButtonY);
        
        infoButton.setSize(baseButtonSize, baseButtonSize);
        infoButton.setPosition(infoButtonX, infoButtonY);
    }
    
    @Override
    protected void updateGame(float delta) {
        // Mettre à jour le stage d'input
        if (inputStage != null) {
            inputStage.act(delta);
        }
        
        // Mettre à jour la transition de replay
        if (isReplayTransitioning) {
            replayTransitionTimer += delta;
            
            float halfDuration = REPLAY_TRANSITION_DURATION * 0.5f;
            
            if (replayTransitionTimer >= halfDuration - EPSILON && replayTransitionTimer < halfDuration + delta) {
                performActualReset();
            }
            
            if (replayTransitionTimer >= REPLAY_TRANSITION_DURATION - EPSILON) {
                isReplayTransitioning = false;
                replayTransitionTimer = 0f;
            }
        }
        
        // Gérer l'animation de cristallisation
        if (isAnimating) {
            animationTime += delta;
            
            // Générer la texture animée avec la taille de cristaux interpolée
            updateAnimatedTexture();
            
            if (animationTime >= animationDuration - EPSILON) {
                // Fin de l'animation
                finishCrystalizeAnimation();
            }
        }
        
        // Mettre à jour le fondu des boutons et du fond
        if (isButtonsFading) {
            buttonsFadeTimer += delta;
            if (buttonsFadeTimer >= BUTTONS_FADE_DURATION - EPSILON) {
                buttonsFadeTimer = BUTTONS_FADE_DURATION; // Limiter à la durée maximale
            }
        }
        
        // Mettre à jour le fade-in des boutons en phase finale
        if (isFinalPhase && finalButtonsFadeInTimer < FINAL_BUTTONS_FADE_IN_DURATION) {
            finalButtonsFadeInTimer += delta;
            if (finalButtonsFadeInTimer >= FINAL_BUTTONS_FADE_IN_DURATION - EPSILON) {
                finalButtonsFadeInTimer = FINAL_BUTTONS_FADE_IN_DURATION;
            }
        }
        
        // Mettre à jour le système de debug
        if (debugManager != null) {
            debugManager.update(delta);
        }
        
        
        // Mettre à jour le dialogue
        if (dialogueManager != null) {
            dialogueManager.update(delta);
        }
    }
    
    /**
     * Met à jour la texture animée avec interpolation
     */
    private void updateAnimatedTexture() {
        float progress = calculateAnimationProgress();
        float currentCrystalSize = interpolateCrystalSize(progress);
        
        // Si la taille de cristal est <= 1, utiliser directement l'image originale sans shader
        // pour éviter les artefacts
        if (currentCrystalSize <= 1.0f + EPSILON) {
            animatedTexture = originalImageTexture;
            return;
        }
        
        try {
            animatedTexture = applyCrystallizeShader(originalImageTexture, currentCrystalSize);
        } catch (Exception e) {
            Gdx.app.error("CrystalizeGuessGameScreen", "Erreur lors de la génération de la texture animée: " + e.getMessage());
            // Stack trace logged automatically
            // En cas d'erreur, utiliser l'image originale
            animatedTexture = originalImageTexture;
        }
    }
    
    /**
     * Calcule le progrès de l'animation (0.0 à 1.0)
     */
    private float calculateAnimationProgress() {
        return Math.min(animationTime / animationDuration, 1.0f);
    }
    
    /**
     * Interpole la taille de cristal entre start et end
     */
    private float interpolateCrystalSize(float progress) {
        return startCrystalSize + (endCrystalSize - startCrystalSize) * progress;
    }
    
    /**
     * Termine l'animation de cristallisation
     */
    private void finishCrystalizeAnimation() {
        Gdx.app.log("CrystalizeGuessGameScreen", "=== FIN ANIMATION cristallisation ===");
        
        // Mettre à jour la taille de cristal actuelle
        currentCrystalSize = endCrystalSize;
        
        disposeOldTexture();
        
        // Si la taille finale est <= 1, utiliser directement l'image originale sans shader
        if (endCrystalSize <= 1) {
            currentCrystalizedTexture = originalImageTexture;
            animatedTexture = null;
            Gdx.app.log("CrystalizeGuessGameScreen", "Taille de cristal <= 1, utilisation de l'image originale sans shader");
        } else {
            updateCurrentTexture();
        }
        
        resetAnimation();
        
        // Si c'est l'animation de révélation finale, afficher l'image complète
        if (gameWon && endCrystalSize <= 1) {
            Gdx.app.log("CrystalizeGuessGameScreen", "Révélation finale terminée");
            // Activer la phase finale
            isFinalPhase = true;
            finalButtonsFadeInTimer = 0f; // Démarrer le fade-in des boutons
            
            // Démarrer le dialogue quand la phase finale commence (toujours, même en replay)
            if (dialogueManager == null && theme != null && theme.getConversationPath() != null) {
                String sequenceName = wasAlreadyWon ? "anecdotes" : "victory";
                dialogueManager = new DialogueManager(theme.getConversationPath(), sequenceName, viewport);
                
                // Si c'est la première victoire, configurer le callback pour la transition vers "anecdotes"
                if (!wasAlreadyWon) {
                    dialogueManager.setEndCallback(new DialogueManager.SequenceEndCallback() {
                        @Override
                        public void onSequenceEnd() {
                            // Activer l'attente d'un clic sur le personnage pour charger "anecdotes"
                            dialogueManager.setWaitingForNextSequenceClick(true);
                        }
                    });
                }
                
                if (wasAlreadyWon) {
                    dialogueManager.showImmediately();
                }
                // Configurer le handler pour les boutons
                dialogueManager.setButtonClickHandler((x, y) -> {
                    return closeButton.contains(x, y) || 
                           (isFinalPhase && replayButton.contains(x, y)) ||
                           (!isFinalPhase && infoButton.contains(x, y));
                });
            }
        }
    }
    
    
    /**
     * Applique le shader avec les paramètres de debug
     */
    private void applyDebugShader() {
        if (crystallizeShader != null && originalImageTexture != null && debugManager != null) {
           
            // Libérer l'ancienne texture si nécessaire
            if (currentCrystalizedTexture != null && currentCrystalizedTexture != originalImageTexture) {
                currentCrystalizedTexture.dispose();
            }
            
            // Appliquer le shader avec les paramètres de debug
            currentCrystalizedTexture = applyCrystallizeShader(originalImageTexture, debugManager.getDebugCrystalSize());
        }
    }
    
    /**
     * Libère l'ancienne texture si nécessaire
     */
    private void disposeOldTexture() {
        // Ne pas disposer currentCrystalizedTexture car elle peut provenir d'un FrameBuffer
        // Le FrameBuffer sera disposé automatiquement lors de la création d'un nouveau
        // ou dans dispose()
    }
    
    /**
     * Met à jour la texture actuelle avec la texture animée
     */
    private void updateCurrentTexture() {
        currentCrystalizedTexture = animatedTexture;
        animatedTexture = null;
    }
    
    /**
     * Réinitialise l'état de l'animation
     */
    private void resetAnimation() {
        isAnimating = false;
        animationTime = 0.0f;
    }
    
    @Override
    protected void renderGame() {
        // Calculer l'alpha du background (même timing que les boutons)
        float bgAlpha = isButtonsFading ? (1f - buttonsFadeTimer / BUTTONS_FADE_DURATION) : 1f;
        bgAlpha = Math.max(0f, bgAlpha);
        
        // Toujours dessiner le fond de couleur en premier
        batch.setColor(backgroundColor);
        batch.draw(whiteTexture, 0, 0, DisplayConfig.WORLD_WIDTH, viewport.getWorldHeight());
        
        // Dessiner le background par-dessus avec fade pendant le fade des boutons
        // Masquer le background en phase finale (seulement la peinture est visible)
        if (backgroundTexture != null && (isButtonsFading || !gameWon) && !isFinalPhase) {
            batch.setColor(1, 1, 1, bgAlpha);
            
            // Utiliser les paramètres HSL du debug manager si en mode debug, sinon les paramètres normaux
            float bgHue, bgSaturation, bgLightness;
            if (debugManager != null && debugManager.isDebugMode()) {
                bgHue = debugManager.getDebugBackgroundHue();
                bgSaturation = debugManager.getDebugBackgroundSaturation();
                bgLightness = debugManager.getDebugBackgroundLightness();
            } else {
                bgHue = backgroundHue;
                bgSaturation = backgroundSaturation;
                bgLightness = backgroundLightness;
            }
            
            // Appliquer le shader HSL pour la colorisation avec dimensions calculées (crop)
            com.widedot.calendar.shaders.HSLShader.begin(batch, bgHue, bgSaturation, bgLightness);
            batch.draw(backgroundTexture, currentBgX, currentBgY, currentBgWidth, currentBgHeight);
            com.widedot.calendar.shaders.HSLShader.end(batch);
            
            // Reset color
            batch.setColor(1, 1, 1, 1);
        }
        
        // Dessiner l'image (cristallisée ou originale selon l'état)
        drawImage();
        
        // Dessiner les informations de debug si en mode debug
        if (debugManager != null) {
            debugManager.drawDebugInfo(batch, viewport.getWorldHeight());
        }
        
        // Dessiner le panneau d'info si visible
        if (showInfoPanel) {
            drawInfoPanel();
        }
        
        // IMPORTANT : Terminer le batch principal avant de dessiner le Stage
        // Le Stage gère son propre batch et doit être dessiné séparément pour éviter les conflits de shader/projection
        batch.end();
        
        // Dessiner le stage d'input par-dessus tous les éléments graphiques (seulement si visible et pas en phase finale)
        if (inputStage != null && inputBarVisible && !isFinalPhase) {
            inputStage.act(Gdx.graphics.getDeltaTime());
            inputStage.draw();
        }
        
        // Redémarrer le batch principal pour les boutons et l'overlay
        batch.begin();
        batch.setProjectionMatrix(camera.combined);
        
        // Dessiner les boutons (close, replay, info) par-dessus la barre d'input
        drawGameInterface();
        
        // Dessiner le dialogue en phase finale
        if (dialogueManager != null && isFinalPhase) {
            dialogueManager.draw(batch);
        }
        
        // Dessiner l'overlay de transition pour le replay (par-dessus tout, y compris le dialogue)
        if (isReplayTransitioning) {
            drawReplayTransitionOverlay();
        }
    }
    
    /**
     * Dessine l'overlay noir pour la transition de replay
     */
    private void drawReplayTransitionOverlay() {
        float halfDuration = REPLAY_TRANSITION_DURATION * 0.5f;
        float alpha = 0f;
        
        if (replayTransitionTimer < halfDuration) {
            // Fade-out : alpha passe de 0.0 à 1.0
            alpha = replayTransitionTimer / halfDuration;
        } else {
            // Fade-in : alpha passe de 1.0 à 0.0
            float fadeInProgress = (replayTransitionTimer - halfDuration) / halfDuration;
            alpha = 1.0f - fadeInProgress;
        }
        
        // Dessiner l'overlay noir par-dessus tout
        batch.setColor(0f, 0f, 0f, alpha);
        batch.draw(whiteTexture, 0, 0, DisplayConfig.WORLD_WIDTH, viewport.getWorldHeight());
        batch.setColor(1f, 1f, 1f, 1f); // Réinitialiser la couleur
    }
    
    /**
     * Calcule les dimensions et position d'affichage pour une texture
     * en respectant les proportions et en centrant l'image
     */
    private DisplayInfo calculateDisplayInfo(Texture texture) {
        float screenWidth = DisplayConfig.WORLD_WIDTH;
        float screenHeight = viewport.getWorldHeight();
        float imageWidth = texture.getWidth();
        float imageHeight = texture.getHeight();
        float textureAspect = imageWidth / imageHeight;
        float screenAspect = screenWidth / screenHeight;
        
        float displayWidth, displayHeight, displayX, displayY;
        
        if (textureAspect > screenAspect) {
            // L'image est plus large que l'écran, ajuster la hauteur
            displayWidth = screenWidth;
            displayHeight = screenWidth / textureAspect;
            displayX = 0;
            displayY = (screenHeight - displayHeight) / 2;
        } else {
            // L'image est plus haute que l'écran, ajuster la largeur
            displayHeight = screenHeight;
            displayWidth = screenHeight * textureAspect;
            displayX = (screenWidth - displayWidth) / 2;
            displayY = 0;
        }
        
        return new DisplayInfo(displayX, displayY, displayWidth, displayHeight);
    }
    
    /**
     * Classe interne pour stocker les informations d'affichage
     */
    private static class DisplayInfo {
        final float x, y, width, height;
        
        DisplayInfo(float x, float y, float width, float height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }
    
    private void drawImage() {
        Texture textureToDraw = getCurrentTexture();
        
        if (textureToDraw == null) {
            Gdx.app.log("CrystalizeGuessGameScreen", "ERREUR: textureToDraw est null !");
            return;
        }
        
        // En phase finale, dessiner un fond noir derrière la peinture (comme QNA)
        if (isFinalPhase) {
            batch.setColor(0f, 0f, 0f, 1f);
            batch.draw(whiteTexture, 0, 0, DisplayConfig.WORLD_WIDTH, viewport.getWorldHeight());
            batch.setColor(1, 1, 1, 1);
        }
        
        // Toutes les textures ont les mêmes dimensions réelles, donc on peut utiliser
        // les dimensions de la texture affichée pour calculer l'affichage
        DisplayInfo displayInfo = calculateDisplayInfo(textureToDraw);
        
        batch.setColor(1, 1, 1, 1);
        batch.draw(textureToDraw, displayInfo.x, displayInfo.y, displayInfo.width, displayInfo.height);
    }
    
    /**
     * Détermine quelle texture afficher selon l'état du jeu
     */
    private Texture getCurrentTexture() {
        // Toujours afficher l'animation en priorité si elle est active
        if (isAnimating && animatedTexture != null) {
            return animatedTexture;
        } else if (gameFinished && !isAnimating) {
            // Afficher l'image originale seulement si le jeu est terminé ET qu'il n'y a plus d'animation
            return originalImageTexture;
        } else {
            return currentCrystalizedTexture;
        }
    }
    
    private void drawGameInterface() {
        if (isFinalPhase) {
            // Phase finale : afficher close et replay avec fade-in
            float finalAlpha = getFinalButtonsAlpha();
            drawCloseButton(finalAlpha);
            drawReplayButton(finalAlpha);
            // Masquer le bouton info en phase finale
        } else {
            // Phase normale : calculer l'alpha pour les boutons (fade out si victoire)
            float buttonsAlpha = isButtonsFading ? (1f - buttonsFadeTimer / BUTTONS_FADE_DURATION) : 1f;
            buttonsAlpha = Math.max(0f, buttonsAlpha);
            
            // Dessiner les boutons avec fade out
            if (!isButtonsFading || buttonsAlpha > 0f) {
                drawCloseButton(buttonsAlpha);
                drawInfoButton(buttonsAlpha);
            }
        }
    }
    
    private void drawCloseButton(float alpha) {
        if (closeButtonTexture != null) {
            batch.setColor(1, 1, 1, alpha);
            batch.draw(closeButtonTexture, closeButton.x, closeButton.y, 
                      closeButton.width, closeButton.height);
            batch.setColor(1, 1, 1, 1); // Reset
        }
    }
    
    private void drawReplayButton(float alpha) {
        if (replayButtonTexture != null) {
            batch.setColor(1, 1, 1, alpha);
            batch.draw(replayButtonTexture, replayButton.x, replayButton.y, 
                      replayButton.width, replayButton.height);
            batch.setColor(1, 1, 1, 1); // Reset
        }
    }
    
    private void drawInfoButton(float alpha) {
        if (infoButtonTexture != null) {
            batch.setColor(1, 1, 1, alpha);
            batch.draw(infoButtonTexture, infoButton.x, infoButton.y, 
                      infoButton.width, infoButton.height);
            batch.setColor(1, 1, 1, 1); // Reset
        }
    }
    
    /**
     * Vérifie si on est en phase finale (peinture complètement révélée)
     */
    private boolean isInFinalPhase() {
        return isFinalPhase;
    }
    
    /**
     * Obtient l'alpha pour les boutons de fin (close et replay) - fade in avec la peinture
     * Similaire à QnaAnimationManager.getFinalButtonsAlpha()
     */
    private float getFinalButtonsAlpha() {
        if (isFinalPhase) {
            // Les boutons apparaissent en fondu avec la peinture
            float alpha = finalButtonsFadeInTimer / FINAL_BUTTONS_FADE_IN_DURATION;
            
            // Si l'animation est terminée, les boutons sont complètement visibles
            if (finalButtonsFadeInTimer >= FINAL_BUTTONS_FADE_IN_DURATION - EPSILON) {
                return 1.0f;
            }
            
            return Math.max(0f, Math.min(1f, alpha));
        }
        return 1.0f;
    }
    
    // Méthodes drawSubmitButton et drawUserInput supprimées - remplacées par TopInputBar
    
    /**
     * Dessine l'image d'aide en overlay (suivant les dimensions du background)
     */
    private void drawInfoPanel() {
        if (helpImageTexture == null) return;
        
        // Utiliser les mêmes dimensions que le background (avec crop)
        float screenWidth = DisplayConfig.WORLD_WIDTH;
        float screenHeight = viewport.getWorldHeight();
        float imageAspect = (float)helpImageTexture.getWidth() / helpImageTexture.getHeight();
        float screenRatio = screenWidth / screenHeight;
        
        float bgX, bgY, bgWidth, bgHeight;
        if (screenRatio > imageAspect) {
            // Écran plus large : fitter en largeur, crop en hauteur
            bgWidth = screenWidth;
            bgHeight = bgWidth / imageAspect;
            bgX = 0;
            bgY = (screenHeight - bgHeight) / 2;
        } else {
            // Écran plus haut : fitter en hauteur, crop en largeur
            bgHeight = screenHeight;
            bgWidth = bgHeight * imageAspect;
            bgX = (screenWidth - bgWidth) / 2;
            bgY = 0;
        }
        
        // Dessiner l'image d'aide aux mêmes dimensions que le background
        batch.setColor(1, 1, 1, 1);
        batch.draw(helpImageTexture, bgX, bgY, bgWidth, bgHeight);
    }
    
    
    @Override
    public void resize(int width, int height) {
        super.resize(width, height);
        updateButtonPositions();
        calculateBackgroundDimensions();
        
        // Mettre à jour le stage d'input
        if (inputStage != null) {
            inputStage.getViewport().update(width, height, true);
        }
    }
    
    @Override
    public void dispose() {
        super.dispose();
        whiteTexture.dispose();
        if (originalImageTexture != null) originalImageTexture.dispose();
        // currentCrystalizedTexture et animatedTexture proviennent du FrameBuffer, ne pas les disposer séparément
        if (crystallizeShader != null) {
            crystallizeShader.dispose();
        }
        if (currentFrameBuffer != null) {
            currentFrameBuffer.dispose();
        }
        if (closeButtonTexture != null) closeButtonTexture.dispose();
        if (replayButtonTexture != null) replayButtonTexture.dispose();
        if (infoButtonTexture != null) infoButtonTexture.dispose();
        if (backgroundTexture != null) backgroundTexture.dispose();
        if (helpImageTexture != null) helpImageTexture.dispose();
        if (winSound != null) winSound.dispose();
        if (wrongSound != null) wrongSound.dispose();
        if (failedSound != null) failedSound.dispose();
        
        // Disposer le stage d'input
        if (inputStage != null) {
            inputStage.dispose();
        }
        if (inputSkin != null) {
            inputSkin.dispose();
        }
        if (dialogueManager != null) {
            dialogueManager.dispose();
        }
    }
}

