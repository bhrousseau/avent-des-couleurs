package com.widedot.calendar.gwt;

import com.badlogic.gdx.Gdx;
import com.widedot.calendar.IosKeyboardBridge;
import com.widedot.calendar.platform.PlatformInfo;

/**
 * Implémentation GWT de PlatformInfo
 * Détecte les navigateurs mobiles via user-agent et gère le clavier iOS/Android
 * Gère les différences entre iOS (iPhone/iPad) et Android
 */
public class GwtPlatformInfo implements PlatformInfo {
    private static GwtPlatformInfo currentInstance;
    private Boolean isIOS;
    private Boolean isAndroid;
    private Boolean isIPad;
    private Boolean isIPhone;
    private boolean hasPhysicalKeyboard;
    
    public GwtPlatformInfo() {
        currentInstance = this;
        detectPlatform();
        if (isIPad()) {
            installPhysicalKeyboardDetector();
        }
    }
    
    public static GwtPlatformInfo getCurrentInstance() {
        return currentInstance;
    }
    
    /**
     * Détecte la plateforme une seule fois au démarrage
     */
    private native void detectPlatform() /*-{
        var ua = $wnd.navigator.userAgent || "";
        var platform = $wnd.navigator.platform || "";
        
        // iOS 13+ sur iPad peut se faire passer pour macOS - détection améliorée
        var isIPad = /iPad/.test(ua) || 
            (/Macintosh/.test(ua) && /Mobile/.test(ua) && 'ontouchend' in document);
        var isIPhone = /iPhone/.test(ua) && !window.MSStream;
        var isIOS = isIPad || isIPhone;
        var isAndroid = /Android/.test(ua);
        
        this.@com.widedot.calendar.gwt.GwtPlatformInfo::isIOS = isIOS;
        this.@com.widedot.calendar.gwt.GwtPlatformInfo::isAndroid = isAndroid;
        this.@com.widedot.calendar.gwt.GwtPlatformInfo::isIPad = isIPad;
        this.@com.widedot.calendar.gwt.GwtPlatformInfo::isIPhone = isIPhone;
    }-*/;
    
    @Override
    public boolean isMobileBrowser() {
        String userAgent = getUserAgent();
        return userAgent.contains("Android") || 
               userAgent.contains("iPhone") || 
               userAgent.contains("iPad") || 
               userAgent.contains("Mobile");
    }
    
    /**
     * Vérifie si on est sur iOS (iPhone ou iPad)
     */
    public boolean isIOS() {
        return isIOS != null && isIOS;
    }
    
    /**
     * Vérifie si on est sur Android
     */
    public boolean isAndroid() {
        return isAndroid != null && isAndroid;
    }
    
    /**
     * Vérifie si on est sur iPad (nécessite parfois un traitement différent)
     */
    public boolean isIPad() {
        return isIPad != null && isIPad;
    }
    
    /**
     * Vérifie si on est sur iPhone
     */
    public boolean isIPhone() {
        return isIPhone != null && isIPhone;
    }
    
    @Override
    public void onVirtualKeyboardRequest(boolean visible) {
        if (isMobileBrowser()) {
            // Si un clavier physique est connecté sur iPad, ne pas afficher le clavier virtuel
            if (isIPad() && hasPhysicalKeyboard && visible) {
                return;
            }
            String placeholder = "Tapez votre réponse...";
            IosKeyboardBridge.show(visible, placeholder, isIOS(), isIPad());
        }
    }
    
    /**
     * Installe le détecteur de clavier physique pour iPad
     * Détecte en temps réel si un clavier physique est connecté/déconnecté
     */
    private native void installPhysicalKeyboardDetector() /*-{
        var self = this;
        var lastPhysicalKeyboardCheck = Date.now();
        var keyboardTimeout = null;
        
        // Détecter le clavier physique via les événements keydown/keyup
        // Un clavier physique génère des événements même sans input focusé
        var checkPhysicalKeyboard = function() {
            // Si on a reçu un événement clavier récemment sans input focusé,
            // c'est probablement un clavier physique
            var now = Date.now();
            var timeSinceLastCheck = now - lastPhysicalKeyboardCheck;
            
            // Réinitialiser le timeout
            if (keyboardTimeout) {
                clearTimeout(keyboardTimeout);
            }
            
            // Si aucun événement clavier depuis 2 secondes, considérer comme clavier virtuel uniquement
            keyboardTimeout = setTimeout(function() {
                var hadKeyboard = self.@com.widedot.calendar.gwt.GwtPlatformInfo::hasPhysicalKeyboard;
                self.@com.widedot.calendar.gwt.GwtPlatformInfo::hasPhysicalKeyboard = false;
                
                // Notifier le changement seulement si l'état a changé
                if (hadKeyboard) {
                    // Clavier physique déconnecté
                    $wnd.console && $wnd.console.log("Clavier physique déconnecté");
                }
            }, 2000);
        };
        
        // Écouter les événements clavier au niveau du document
        var handleKeyDown = function(e) {
            var activeElement = document.activeElement;
            var isInputFocused = activeElement && (
                activeElement.tagName === 'INPUT' ||
                activeElement.tagName === 'TEXTAREA' ||
                activeElement.contentEditable === 'true'
            );
            
            // Si on reçoit un événement clavier sans input focusé, c'est un clavier physique
            if (!isInputFocused) {
                lastPhysicalKeyboardCheck = Date.now();
                
                if (!self.@com.widedot.calendar.gwt.GwtPlatformInfo::hasPhysicalKeyboard) {
                    self.@com.widedot.calendar.gwt.GwtPlatformInfo::hasPhysicalKeyboard = true;
                    $wnd.console && $wnd.console.log("Clavier physique détecté");
                }
                checkPhysicalKeyboard();
            }
        };
        
        // Utiliser visualViewport pour détecter l'apparition/disparition du clavier virtuel
        // Quand le clavier virtuel apparaît, la hauteur du viewport diminue
        var lastViewportHeight = window.innerHeight;
        var handleViewportResize = function() {
            var currentHeight = window.innerHeight;
            var heightDiff = lastViewportHeight - currentHeight;
            
            // Si la hauteur diminue significativement (> 150px), c'est le clavier virtuel
            if (heightDiff > 150) {
                if (self.@com.widedot.calendar.gwt.GwtPlatformInfo::hasPhysicalKeyboard) {
                    self.@com.widedot.calendar.gwt.GwtPlatformInfo::hasPhysicalKeyboard = false;
                    $wnd.console && $wnd.console.log("Clavier virtuel détecté (viewport réduit)");
                }
            }
            // Si la hauteur augmente significativement, le clavier virtuel disparaît
            else if (heightDiff < -50) {
                // Le clavier virtuel disparaît, mais on ne sait pas si un clavier physique est connecté
                // La détection se fera lors du prochain événement keydown
            }
            
            lastViewportHeight = currentHeight;
        };
        
        // Écouter les événements touch sur les inputs
        // Si on touche un input, on veut probablement le clavier virtuel
        var handleInputFocus = function(e) {
            var target = e.target;
            if (target && (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA')) {
                // Si on touche un input, désactiver temporairement la détection de clavier physique
                // pour permettre l'affichage du clavier virtuel
                setTimeout(function() {
                    // Si aucun événement clavier physique dans les 200ms suivants,
                    // considérer qu'on veut le clavier virtuel
                    var hadKeyboard = self.@com.widedot.calendar.gwt.GwtPlatformInfo::hasPhysicalKeyboard;
                    if (hadKeyboard) {
                        // Attendre un peu pour voir si un clavier physique génère un événement
                        setTimeout(function() {
                            // Si toujours pas d'événement clavier physique, utiliser le virtuel
                            var activeElement = document.activeElement;
                            if (activeElement === target) {
                                self.@com.widedot.calendar.gwt.GwtPlatformInfo::hasPhysicalKeyboard = false;
                                $wnd.console && $wnd.console.log("Clavier virtuel demandé via focus input");
                            }
                        }, 300);
                    }
                }, 50);
            }
        };
        
        // Installer les listeners
        document.addEventListener('keydown', handleKeyDown, true);
        document.addEventListener('focus', handleInputFocus, true);
        
        // Utiliser visualViewport si disponible (iOS Safari, Chrome moderne)
        if (window.visualViewport) {
            window.visualViewport.addEventListener('resize', handleViewportResize);
        } else {
            // Fallback pour navigateurs sans visualViewport
            window.addEventListener('resize', handleViewportResize);
        }
        
        // Vérification initiale : essayer de détecter si un clavier est déjà connecté
        // En écoutant les événements pendant une courte période
        setTimeout(function() {
            // Si aucun événement clavier après 500ms, considérer qu'il n'y a pas de clavier physique
            if (!self.@com.widedot.calendar.gwt.GwtPlatformInfo::hasPhysicalKeyboard) {
                // Tester en créant un événement de test (ne fonctionne pas toujours)
                // La détection se fera dynamiquement lors de l'utilisation
            }
        }, 500);
    }-*/;
    
    /**
     * Vérifie si un clavier physique est actuellement connecté
     */
    public boolean hasPhysicalKeyboard() {
        return hasPhysicalKeyboard;
    }
    
    @Override
    public void onKeyboardInsetsChanged(int bottomInsetPx) {
        // Plus de positionnement dynamique nécessaire
        // Mais on pourrait utiliser cette info pour ajuster l'UI si nécessaire
    }
    
    private native String getUserAgent() /*-{
        return $wnd.navigator.userAgent || "";
    }-*/;
}
