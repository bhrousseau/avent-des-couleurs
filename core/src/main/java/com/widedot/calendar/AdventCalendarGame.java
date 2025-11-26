package com.widedot.calendar;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.Preferences;
import com.widedot.calendar.config.Config;
import com.widedot.calendar.game.DynamicGameScreenFactory;
import com.widedot.calendar.config.ThemeManager;
import com.widedot.calendar.data.Theme;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.math.RandomXS128;
import com.badlogic.gdx.utils.TimeUtils;
import com.widedot.calendar.game.GameState;
import com.widedot.calendar.utils.GwtCompatibleDateUtils;

/**
 * Classe principale du jeu
 */
public class AdventCalendarGame extends Game {
   
    // Batch graphique
    private SpriteBatch batch;
    
    // Gestion temporelle
    private long currentTime;
    private final Config config;
    
    // Fabrique d'écrans de jeu
    private final DynamicGameScreenFactory gameScreenFactory;
    
    // Gestionnaires
    private final ThemeManager themeManager;
    private final GameState gameState;
    
    // Maps pour stocker l'état des peintures
    private final ObjectMap<Integer, Boolean> unlockedPaintings;
    private final ObjectMap<Integer, Integer> scores;
    private final ObjectMap<Integer, Boolean> visitedPaintings;
    private final RandomXS128 random;
    
    // Flag pour savoir si l'intro a déjà été jouée
    private boolean introPlayed = false;
    
    // Flag pour savoir si help-intro a déjà été jouée
    private boolean helpIntroPlayed = false;
    
    // Flag pour savoir si on vient juste de gagner le jour 24 (pour déclencher l'outro)
    private boolean justWonDay24 = false;
    
    // Nom des préférences pour la sauvegarde
    private static final String PREFERENCES_NAME = "advent_calendar_save";
    private static final String KEY_UNLOCKED_PREFIX = "unlocked_";
    private static final String KEY_SCORE_PREFIX = "score_";
    private static final String KEY_VISITED_PREFIX = "visited_";
    private static final String KEY_INTRO_PLAYED = "intro_played";
    private static final String KEY_HELP_INTRO_PLAYED = "help_intro_played";
    
    /**
     * Constructeur
     */
    public AdventCalendarGame() {
        this.batch = new SpriteBatch();
        this.config = Config.getInstance();
        this.gameScreenFactory = DynamicGameScreenFactory.getInstance();
        this.themeManager = ThemeManager.getInstance();
        
        this.unlockedPaintings = new ObjectMap<>();
        this.scores = new ObjectMap<>();
        this.visitedPaintings = new ObjectMap<>();
        
        // Initialiser le générateur aléatoire
        this.random = new RandomXS128();
        
        // Initialiser le GameState
        this.gameState = GameState.getInstance(this);
        this.gameState.initializeGameSeed(config.getGameSeed());
        
        // Initialiser tous les tableaux comme verrouillés
        for (int i = 1; i <= 24; i++) {
            unlockedPaintings.put(i, false);
            scores.put(i, 0);
            visitedPaintings.put(i, false);
        }
        
        // Charger l'état de la partie depuis les préférences
        loadGameState();
        
        // En mode test, tous les jours sont déverrouillés seulement si unlocked=true
        if (config.isTestModeEnabled() && config.isTestUnlocked()) {
            for (int i = 1; i <= 24; i++) {
                unlockedPaintings.put(i, true);
            }
        }
        
        this.currentTime = TimeUtils.millis();
    }
    
    /**
     * Récupère la fabrique d'écrans de jeu
     * @return La fabrique d'écrans de jeu
     */
    public DynamicGameScreenFactory getGameScreenFactory() {
        return gameScreenFactory;
    }
    
    /**
     * Sauvegarde l'état actuel du jeu dans les préférences
     */
    public void saveGameState() {
        Preferences prefs = Gdx.app.getPreferences(PREFERENCES_NAME);
        Gdx.app.log("AdventCalendarGame", "Sauvegarde de l'état du jeu dans le répertoire: " + Gdx.files.getLocalStoragePath());
        // Sauvegarder l'état de déverrouillage
        for (int i = 1; i <= 24; i++) {
            prefs.putBoolean(KEY_UNLOCKED_PREFIX + i, unlockedPaintings.get(i));
        }
        
        // Sauvegarder les scores
        for (int i = 1; i <= 24; i++) {
            prefs.putInteger(KEY_SCORE_PREFIX + i, scores.get(i));
        }
        
        // Sauvegarder l'état de visite
        for (int i = 1; i <= 24; i++) {
            prefs.putBoolean(KEY_VISITED_PREFIX + i, visitedPaintings.get(i));
        }
        
        // Sauvegarder le flag d'intro
        prefs.putBoolean(KEY_INTRO_PLAYED, introPlayed);
        
        // Sauvegarder le flag help-intro
        prefs.putBoolean(KEY_HELP_INTRO_PLAYED, helpIntroPlayed);
        
        // Enregistrer les changements
        prefs.flush();
        Gdx.app.log("AdventCalendarGame", "État du jeu sauvegardé");
    }
    
    /**
     * Charge l'état du jeu depuis les préférences
     */
    public void loadGameState() {
        // Si on est en mode test et que use_save est false, ne pas charger la sauvegarde
        if (config.isTestModeEnabled() && !config.isTestUseSave()) {
            Gdx.app.log("AdventCalendarGame", "Mode test avec use_save=false : pas de chargement de la sauvegarde");
            return;
        }

        Preferences prefs = Gdx.app.getPreferences(PREFERENCES_NAME);
        
        // Vérifier si des préférences existent
        boolean hasPrefs = false;
        for (int i = 1; i <= 24; i++) {
            if (prefs.contains(KEY_UNLOCKED_PREFIX + i)) {
                hasPrefs = true;
                break;
            }
        }
        
        if (!hasPrefs) {
            Gdx.app.log("AdventCalendarGame", "Aucune sauvegarde trouvée, utilisation des valeurs par défaut");
            return;
        }
        
        // Charger l'état de déverrouillage
        for (int i = 1; i <= 24; i++) {
            if (prefs.contains(KEY_UNLOCKED_PREFIX + i)) {
                unlockedPaintings.put(i, prefs.getBoolean(KEY_UNLOCKED_PREFIX + i));
            }
        }
        
        // Charger les scores
        for (int i = 1; i <= 24; i++) {
            if (prefs.contains(KEY_SCORE_PREFIX + i)) {
                scores.put(i, prefs.getInteger(KEY_SCORE_PREFIX + i));
            }
        }
        
        // Charger l'état de visite
        for (int i = 1; i <= 24; i++) {
            if (prefs.contains(KEY_VISITED_PREFIX + i)) {
                visitedPaintings.put(i, prefs.getBoolean(KEY_VISITED_PREFIX + i));
            }
        }
        
        // Charger le flag d'intro
        if (prefs.contains(KEY_INTRO_PLAYED)) {
            introPlayed = prefs.getBoolean(KEY_INTRO_PLAYED);
        }
        
        // Charger le flag help-intro
        if (prefs.contains(KEY_HELP_INTRO_PLAYED)) {
            helpIntroPlayed = prefs.getBoolean(KEY_HELP_INTRO_PLAYED);
        }
        
        Gdx.app.log("AdventCalendarGame", "État du jeu chargé");
    }
    
    /**
     * Vérifie si un jour peut être déverrouillé
     * @param day L'ID du jour à vérifier
     * @return true si le jour peut être déverrouillé, false sinon
     */
    public boolean canUnlock(int day) {
        // Vérifier si le tableau existe
        if (!themeManager.hasThemeForDay(day)) {
            Gdx.app.log("AdventCalendarGame", "Aucun tableau associé au jour " + day);
            return false;
        }
        
        // Vérifier si le jour est déjà déverrouillé
        if (unlockedPaintings.get(day)) {
            Gdx.app.log("AdventCalendarGame", "Le jour " + day + " est déjà déverrouillé");
            return true;
        }
        
        // Vérifier si le jour est valide (entre 1 et 24)
        if (day < 1 || day > 24) {
            Gdx.app.log("AdventCalendarGame", "Le jour " + day + " n'est pas valide (doit être entre 1 et 24)");
            return false;
        }
        
        // Vérifier si le jour est déjà passé ou en cours
        if (!isDayValid(day)) {
            Gdx.app.log("AdventCalendarGame", "Le jour " + day + " n'est pas encore valide (date)");
            return false;
        }
        
        // Cas particulier pour le jour 1 (pas de jour précédent)
        if (day == 1) {
            Gdx.app.log("AdventCalendarGame", "Le jour 1 peut toujours être déverrouillé");
            return true;
        }
        
        // Vérifier si le jour précédent a été déverrouillé et résolu
        int previousDay = day - 1;
        if (!unlockedPaintings.get(previousDay) || scores.get(previousDay) == 0) {
            Gdx.app.log("AdventCalendarGame", "Le jour précédent " + previousDay + " n'a pas été déverrouillé ou résolu");
            return false;
        }
        
        Gdx.app.log("AdventCalendarGame", "Le jour " + day + " peut être déverrouillé");
        return true;
    }
    
    /**
     * Vérifie si un jour est valide (déjà passé ou en cours)
     * @param day L'ID du jour à vérifier
     * @return true si le jour est valide, false sinon
     */
    private boolean isDayValid(int day) {
        String calendarMode = config.getCalendarMode();
        
        // Déterminer la date de référence (date actuelle ou date de test)
        long referenceTime = currentTime;
        
        // En mode test, vérifier si la date de test est dans le futur
        if (config.isTestModeEnabled()) {
            // Créer une date avec les valeurs de test
            long testTime = TimeUtils.millis();
            referenceTime = testTime;
        }

        Gdx.app.log("AdventCalendarGame", "calendarMode: " + calendarMode);
        Gdx.app.log("AdventCalendarGame", "referenceTime: " + referenceTime);
        
        switch (calendarMode) {
            case "month":
                return isValidDayInMonth(day, referenceTime);
            case "year":
                return isValidDayInYear(day, referenceTime);
            default:
                // Mode par défaut est "month"
                return isValidDayInMonth(day, referenceTime);
        }
    }
    
    /**
     * Vérifie si un jour est valide dans le mode "month"
     * @param day Le jour à vérifier (1-24 pour calendrier de l'avent)
     * @param referenceTime La date de référence (actuelle ou de test)
     * @return true si le jour est valide, false sinon
     */
    private boolean isValidDayInMonth(int day, long referenceTime) {
        if (day < 1 || day > 24) {
            return false;
        }
        
        // Récupérer le mois et l'année configurés pour month_mode
        int configuredMonth = config.getMonthModeMonth(); // 0-11 (0 = janvier, 10 = novembre)
        int configuredYear = config.getMonthModeYear();
        
        // Déterminer la date de référence (date actuelle ou date de test)
        long actualReferenceTime = referenceTime;
        if (config.isTestModeEnabled()) {
            // Utiliser la date de test
            actualReferenceTime = GwtCompatibleDateUtils.createTimestamp(
                config.getTestYear(), 
                config.getTestMonth(), 
                config.getTestDay()
            );
        }
        
        int currentYear = GwtCompatibleDateUtils.getYear(actualReferenceTime);
        int currentMonth = GwtCompatibleDateUtils.getMonth(actualReferenceTime); // 0-11
        int currentDay = GwtCompatibleDateUtils.getDayOfMonth(actualReferenceTime);
        
        // Vérifier si on est dans le bon mois et la bonne année configurés
        if (currentYear != configuredYear || currentMonth != configuredMonth) {
            Gdx.app.log("AdventCalendarGame", "Date actuelle (" + currentYear + "/" + (currentMonth + 1) + "/" + currentDay + 
                       ") ne correspond pas au mois configuré (" + configuredYear + "/" + (configuredMonth + 1) + ")");
            return false;
        }
        
        // Le jour est valide seulement si le jour courant est >= au jour demandé
        boolean isValid = currentDay >= day;
        Gdx.app.log("AdventCalendarGame", "Jour " + day + " est " + (isValid ? "valide" : "invalide") + 
                   " (jour courant: " + currentDay + ", mois: " + (currentMonth + 1) + ", année: " + currentYear + ")");
        return isValid;
    }
    
    /**
     * Vérifie si un jour est valide dans le mode "year"
     * @param day Le jour à vérifier (jour de l'année)
     * @param referenceTime La date de référence (actuelle ou de test)
     * @return true si le jour est valide, false sinon
     */
    private boolean isValidDayInYear(int day, long referenceTime) {
        if (day < 1 || day > 366) { // 366 pour supporter les années bissextiles
            return false;
        }
        
        // Vérifier si l'année spécifiée est bissextile
        long targetTimeYear = referenceTime / (1000 * 60 * 60 * 24 * 365);
        long targetTime = referenceTime;
        if (config.isTestModeEnabled()) {
            targetTime = TimeUtils.millis();
        }
        long maxDayInYear = 365;
        
        // Si le jour demandé dépasse le nombre de jours dans l'année, c'est invalide
        if (day > maxDayInYear) {
            return false;
        }
        
        // Le jour est valide si le jour courant de l'année est >= au jour demandé
        return referenceTime >= day;
    }
    
    /**
     * Déverrouille un tableau
     * @param day L'ID du jour à déverrouiller
     * @return true si le jour a été déverrouillé, false sinon
     */
    public boolean unlock(int day) {
        if (canUnlock(day)) {
            unlockedPaintings.put(day, true);
            // Réinitialiser l'état de visite
            visitedPaintings.put(day, false);
            
            // Sauvegarder l'état après déverrouillage
            saveGameState();
            
            return true;
        }
        return false;
    }
    
    /**
     * Vérifie si un tableau est déverrouillé
     * @param day L'ID du jour à vérifier
     * @return true si le tableau est déverrouillé, false sinon
     */
    public boolean isUnlocked(int day) {
        return unlockedPaintings.get(day);
    }
    
    /**
     * Vérifie si un tableau a été visité
     * @param day L'ID du jour à vérifier
     * @return true si le tableau a été visité, false sinon
     */
    public boolean isVisited(int day) {
        return visitedPaintings.containsKey(day) && visitedPaintings.get(day);
    }
    
    /**
     * Marque un tableau comme visité
     * @param day L'ID du jour à marquer
     * @param visited true si visité, false sinon
     */
    public void setVisited(int day, boolean visited) {
        visitedPaintings.put(day, visited);
        
        // Si le jour est marqué comme visité (jeu terminé), déverrouiller le jour suivant
        if (visited) {
            int nextDay = day + 1;
            if (nextDay <= 24 && !isUnlocked(nextDay)) {
                Gdx.app.log("AdventCalendarGame", "Jeu du jour " + day + " terminé, déverrouillage automatique du jour " + nextDay);
                unlock(nextDay);
            }
        }
        
        // Sauvegarder l'état après modification de visite
        saveGameState();
    }
    
    /**
     * Récupère le thème associé à un jour
     * @param day L'ID du jour
     * @return Le thème associé au jour ou null si non trouvé
     */
    public Theme getThemeForDay(int day) {
        return themeManager.getThemeByDay(day);
    }
    
    /**
     * Récupère le score d'un jour
     * @param day L'ID du jour
     * @return Le score du jour
     */
    public int getScore(int day) {
        return scores.get(day);
    }
    
    /**
     * Définit le score d'un jour
     * @param day L'ID du jour
     * @param score Le score à définir
     */
    public void setScore(int day, int score) {
        scores.put(day, score);
        
        // Sauvegarder l'état après modification du score
        saveGameState();
    }
    
    /**
     * Lance le jeu associé à un jour
     * @param day L'ID du jour
     */
    public void launchGame(int day) {
        Gdx.app.log("AdventCalendarGame", "launchGame() - Tentative de lancement du mini-jeu pour le jour " + day);
        
        // Vérifier d'abord que le jour est valide et déverrouillé
        if (!isDayValid(day)) {
            Gdx.app.error("AdventCalendarGame", "launchGame() - Le jour " + day + " n'est pas valide");
            return;
        }
        
        if (!isUnlocked(day)) {
            Gdx.app.error("AdventCalendarGame", "launchGame() - Le jour " + day + " n'est pas déverrouillé");
            return;
        }
        
        Gdx.app.log("AdventCalendarGame", "launchGame() - Récupération du thème pour le jour " + day);
        // Récupérer le thème pour ce jour
        Theme theme = getThemeForDay(day);
        if (theme == null) {
            Gdx.app.error("AdventCalendarGame", "launchGame() - Aucun thème trouvé pour le jour " + day);
            return;
        }
        Gdx.app.log("AdventCalendarGame", "launchGame() - Thème trouvé: " + theme.getTitle());
        
        // Récupérer le type de jeu associé au jour
        Gdx.app.log("AdventCalendarGame", "launchGame() - Récupération du template de jeu pour le jour " + day);
        String gameTemplate = themeManager.getGameTemplateForDay(day);
        if (gameTemplate == null || gameTemplate.isEmpty()) {
            Gdx.app.error("AdventCalendarGame", "launchGame() - Aucun type de jeu défini pour le jour " + day);
            return;
        }
        Gdx.app.log("AdventCalendarGame", "launchGame() - Template de jeu: " + gameTemplate);
        
        try {
            // Créer l'écran de jeu correspondant
            Gdx.app.log("AdventCalendarGame", "launchGame() - Appel à gameScreenFactory.createGameScreen()");
            Screen gameScreen = gameScreenFactory.createGameScreen(day, gameTemplate, this);
            Gdx.app.log("AdventCalendarGame", "launchGame() - Écran de jeu créé avec succès: " + gameScreen.getClass().getSimpleName());
            
            // Utiliser l'écran de transition pour passer au jeu
            Gdx.app.log("AdventCalendarGame", "launchGame() - Création de TransitionScreen");
            com.widedot.calendar.screens.TransitionScreen transitionScreen = new com.widedot.calendar.screens.TransitionScreen(this, gameScreen);
            Gdx.app.log("AdventCalendarGame", "launchGame() - TransitionScreen créé, appel à setScreen()");
            setScreen(transitionScreen);
            Gdx.app.log("AdventCalendarGame", "launchGame() - setScreen() terminé avec succès");
        } catch (Throwable e) {
            Gdx.app.error("AdventCalendarGame", "launchGame() - EXCEPTION CATCHÉE: " + e.getClass().getName() + ": " + e.getMessage());
            // Log de la stack trace complète
            StringBuilder stackTrace = new StringBuilder();
            stackTrace.append("Stack trace:\n");
            for (StackTraceElement element : e.getStackTrace()) {
                stackTrace.append("  at ").append(element.toString()).append("\n");
            }
            if (e.getCause() != null) {
                stackTrace.append("Caused by: ").append(e.getCause().getClass().getName()).append(": ").append(e.getCause().getMessage()).append("\n");
                for (StackTraceElement element : e.getCause().getStackTrace()) {
                    stackTrace.append("  at ").append(element.toString()).append("\n");
                }
            }
            Gdx.app.error("AdventCalendarGame", stackTrace.toString());
        }
    }
    
    @Override
    public void create() {
        Gdx.app.log("AdventCalendarGame", "create() called");
        // En mode test, utiliser une date fixe
        if (config.isTestModeEnabled()) {
            currentTime = TimeUtils.millis();
        }
        
        Gdx.app.log("AdventCalendarGame", "Setting screen to AdventCalendarScreen");
        setScreen(new AdventCalendarScreen(this));
        Gdx.app.log("AdventCalendarGame", "AdventCalendarScreen set");
    }
    
    @Override
    public void render() {
        // Effacer l'écran
        Gdx.gl.glClearColor(0, 0, 0, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        
        // Rendre l'écran actif
        super.render();
    }
    
    @Override
    public void resize(int width, int height) {
        super.resize(width, height);
    }
    
    @Override
    public void pause() {
        super.pause();
        // Sauvegarder l'état du jeu lors de la mise en pause (important pour les applications mobiles)
        saveGameState();
    }
    
    @Override
    public void resume() {
        super.resume();
    }
    
    @Override
    public void dispose() {
        // Sauvegarder l'état avant de fermer
        saveGameState();
        
        // Libérer les ressources
        batch.dispose();
        if (getScreen() != null) {
            getScreen().dispose();
        }
    }
    
    /**
     * Récupère le batch graphique
     * @return Le batch graphique
     */
    public SpriteBatch getBatch() {
        return batch;
    }
    
    /**
     * Récupère le générateur aléatoire
     * @return Le générateur aléatoire
     */
    public RandomXS128 getRandom() {
        return random;
    }
    
    /**
     * Récupère l'instance du GameState
     * @return L'instance du GameState
     */
    public GameState getGameState() {
        return gameState;
    }
    
    /**
     * Vérifie si l'intro a déjà été jouée
     * @return true si l'intro a déjà été jouée, false sinon
     */
    public boolean isIntroPlayed() {
        return introPlayed;
    }
    
    /**
     * Marque l'intro comme jouée et sauvegarde
     */
    public void setIntroPlayed(boolean played) {
        introPlayed = played;
        saveGameState();
    }
    
    /**
     * Vérifie si help-intro a déjà été jouée
     */
    public boolean isHelpIntroPlayed() {
        return helpIntroPlayed;
    }
    
    /**
     * Marque help-intro comme jouée et sauvegarde
     */
    public void setHelpIntroPlayed(boolean played) {
        helpIntroPlayed = played;
        saveGameState();
    }
    
    /**
     * Active le flag indiquant qu'on vient juste de gagner le jour 24
     * Appelé depuis les GameScreen lors d'une victoire du jour 24
     */
    public void setJustWonDay24() {
        justWonDay24 = true;
        Gdx.app.log("AdventCalendarGame", "Flag justWonDay24 activé");
    }
    
    /**
     * Vérifie si on vient juste de gagner le jour 24
     * @return true si le flag est activé, false sinon
     */
    public boolean hasJustWonDay24() {
        return justWonDay24;
    }
    
    /**
     * Réinitialise le flag justWonDay24 (appelé après avoir joué l'outro)
     */
    public void clearJustWonDay24() {
        justWonDay24 = false;
        Gdx.app.log("AdventCalendarGame", "Flag justWonDay24 réinitialisé");
    }
} 