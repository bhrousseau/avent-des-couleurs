package com.widedot.calendar.screens;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.widedot.calendar.data.Theme;
import com.widedot.calendar.AdventCalendarScreen;
import com.widedot.calendar.AdventCalendarGame;
import com.widedot.calendar.display.DisplayConfig;
import com.widedot.calendar.display.ViewportManager;
import com.widedot.calendar.display.InputManager;

/**
 * Classe abstraite de base pour tous les écrans de jeu
 */
public abstract class GameScreen implements Screen {
    protected final Game game;
    protected final int dayId;
    protected OrthographicCamera camera;
    protected Viewport viewport;
    protected final SpriteBatch batch;
    protected Theme theme;
    
    // Dimensions actuelles de la fenêtre
    protected float currentWidth;
    protected float currentHeight;

    // Dimensions supprimées - utilisation des ViewRules
    
    // Flag pour éviter la double initialisation
    private boolean isInitialized = false;

    /**
     * Constructeur
     * @param dayId L'identifiant du jour
     * @param game L'instance du jeu
     */
    public GameScreen(int dayId, Game game) {
        this.dayId = dayId;
        this.game = game;
        this.camera = new OrthographicCamera();
        
        // Utiliser le gestionnaire centralisé pour créer le viewport
        this.viewport = ViewportManager.createViewport(camera);
        
        this.batch = new SpriteBatch();
        this.theme = null;
        
        // Initialiser les dimensions avec les valeurs par défaut
        this.currentWidth = DisplayConfig.DEFAULT_WINDOWED_WIDTH;
        this.currentHeight = DisplayConfig.DEFAULT_WINDOWED_HEIGHT;
    }

    /**
     * Charge la peinture associée au jour
     * @param day L'identifiant du jour
     * @return La peinture associée au jour
     */
    protected abstract Theme loadTheme(int day);

    /**
     * Initialise le jeu (appelée une seule fois)
     */
    protected abstract void initializeGame();

    /**
     * Appelée quand l'écran devient actif (peut être appelée plusieurs fois)
     */
    protected void onScreenActivated() {
        // Override dans les classes enfants si nécessaire
        // Exemple: reprendre la musique, réactiver les animations, etc.
    }

    /**
     * Appelée quand l'écran devient inactif
     */
    protected void onScreenDeactivated() {
        // Override dans les classes enfants si nécessaire  
        // Exemple: mettre en pause la musique, arrêter les animations, etc.
    }

    /**
     * Met à jour l'état du jeu
     * @param delta Temps écoulé depuis la dernière mise à jour
     */
    protected abstract void updateGame(float delta);

    /**
     * Affiche le jeu
     */
    protected abstract void renderGame();

    /**
     * Gère les entrées utilisateur
     */
    protected abstract void handleInput();
    
    /**
     * Gère les raccourcis globaux (plein écran, etc.)
     * Délègue au gestionnaire centralisé
     */
    protected void handleGlobalInput() {
        InputManager.handleGlobalInput();
    }
    
    /**
     * Bascule entre mode fenêtré et plein écran
     * @deprecated Utiliser WindowManager.toggleFullscreen() à la place
     */
    @Deprecated
    protected void toggleFullscreen() {
        // Déléguer au gestionnaire centralisé pour compatibilité
        InputManager.handleGlobalInput();
    }

    /**
     * Détermine si les entrées utilisateur doivent être traitées
     * @return true si les entrées peuvent être traitées, false sinon
     */
    protected boolean canHandleInput() {
        // Vérifier si une transition est en cours
        if (TransitionScreen.isTransitionActive()) {
            return false;
        }
        return true;
    }

    @Override
    public void show() {
        Gdx.app.log("GameScreen", "Méthode show de GameScreen appelée pour le jour " + dayId);
        
        // Initialisation lourde (une seule fois)
        if (!isInitialized) {
            Gdx.app.log("GameScreen", "Initialisation de l'écran de jeu pour le jour " + dayId);
            
            // Récupérer le thème pour ce jour
            if (game instanceof AdventCalendarGame) {
                AdventCalendarGame adventGame = (AdventCalendarGame) game;
                
                try {
                    theme = loadTheme(dayId);
                    Gdx.app.log("GameScreen", "Thème chargé: " + (theme != null ? theme.getTitle() : "null"));
                } catch (Throwable e) {
                    Gdx.app.error("GameScreen", "Erreur lors du chargement du thème: " + e.getClass().getName() + ": " + e.getMessage());
                    StringBuilder stackTrace = new StringBuilder();
                    for (StackTraceElement element : e.getStackTrace()) {
                        stackTrace.append("  at ").append(element.toString()).append("\n");
                    }
                    Gdx.app.error("GameScreen", stackTrace.toString());
                }
                
                // Définir un score initial de 0 si non défini
                if (adventGame.getScore(dayId) == 0) {
                    adventGame.setScore(dayId, 0);
                }
            }
            
            // Initialiser le jeu
            initializeGame();
            
            isInitialized = true;
            Gdx.app.log("GameScreen", "Initialisation de l'écran de jeu terminée");
        }
        
        // Activation légère de l'écran (à chaque show())
        onScreenActivated();
    }

    @Override
    public void render(float delta) {
        // Effacer l'écran avec un fond noir
        Gdx.gl.glClearColor(0.0f, 0.0f, 0.0f, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        
        // Mettre à jour la caméra
        viewport.apply();
        camera.update();
        batch.setProjectionMatrix(camera.combined);
        
        // Mettre à jour le jeu
        updateGame(delta);
        
        // Dessiner le jeu
        batch.begin();
        renderGame();
        batch.end();
        
        // Gérer les raccourcis globaux (plein écran)
        handleGlobalInput();
        
        // Gérer les entrées utilisateur seulement si autorisé
        if (canHandleInput()) {
            handleInput();
        }
    }

    @Override
    public void resize(int width, int height) {
        Gdx.app.log("GameScreen", "Redimensionnement de GameScreen: " + width + "x" + height);
        
        // Mettre à jour les dimensions actuelles
        this.currentWidth = width;
        this.currentHeight = height;
        
        // Utiliser le gestionnaire centralisé avec reconfiguration automatique
        this.viewport = ViewportManager.updateViewportWithReconfiguration(viewport, width, height);
        
        // Informations de debug
        Gdx.app.log("GameScreen", "Viewport: " + viewport.getWorldWidth() + "x" + viewport.getWorldHeight());
        Gdx.app.log("GameScreen", "Redimensionnement terminé");
    }

    @Override
    public void hide() {
        Gdx.app.log("GameScreen", "Méthode hide de GameScreen appelée pour le jour " + dayId);
        
        // Désactivation de l'écran
        onScreenDeactivated();
    }

    @Override
    public void pause() {
        Gdx.app.log("GameScreen", "Méthode pause de GameScreen appelée pour le jour " + dayId);
    }

    @Override
    public void resume() {
        Gdx.app.log("GameScreen", "Méthode resume de GameScreen appelée pour le jour " + dayId);
    }

    @Override
    public void dispose() {
        Gdx.app.log("GameScreen", "Méthode dispose de GameScreen appelée pour le jour " + dayId);
        batch.dispose();
    }

    /**
     * Retourne au menu principal (calendrier de l'avent)
     */
    protected void returnToMainMenu() {
        if (game instanceof AdventCalendarGame) {
            AdventCalendarGame adventGame = (AdventCalendarGame) game;
            Screen calendarScreen = new AdventCalendarScreen(adventGame);
            
            // Utiliser l'écran de transition pour revenir au calendrier
            game.setScreen(new com.widedot.calendar.screens.TransitionScreen(game, calendarScreen));
        }
    }
    
    /**
     * Vérifie si le jeu du jour a déjà été résolu
     * @return true si le jeu a déjà été résolu (score > 0), false sinon
     */
    protected boolean isGameAlreadyWon() {
        if (game instanceof AdventCalendarGame) {
            AdventCalendarGame adventGame = (AdventCalendarGame) game;
            // Le jeu est résolu seulement si le score > 0
            // isVisited peut être true même si le jeu n'est pas résolu (juste visité mais perdu)
            return adventGame.getScore(dayId) > 0;
        }
        return false;
    }
} 