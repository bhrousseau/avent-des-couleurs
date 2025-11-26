package com.widedot.calendar;

import com.google.gwt.dom.client.Document;
import com.google.gwt.dom.client.InputElement;
import com.google.gwt.dom.client.Style;
import com.google.gwt.user.client.ui.RootPanel;

/**
 * Bridge pour gérer le clavier natif iOS/Android via un input HTML invisible
 * Nécessaire car Safari iOS n'ouvre le clavier que sur un vrai input focusé
 */
public final class IosKeyboardBridge {
    private static InputElement input;
    private static boolean mounted;

    public static void show(boolean visible, String placeholder) {
        show(visible, placeholder, false, false);
    }
    
    public static void show(boolean visible, String placeholder, boolean isIOS, boolean isIPad) {
        if (visible) {
            ensureMounted(placeholder, isIOS, isIPad);
            focusInputSync(isIPad);
            if (isIPad) {
                forceFocusDelayed();
            }
        } else {
            hide();
        }
    }

    private static void ensureMounted(String placeholder, boolean isIOS, boolean isIPad) {
        if (mounted) {
            input.setAttribute("placeholder", placeholder != null ? placeholder : "");
            return;
        }
        
        input = Document.get().createTextInputElement();
        input.setId("gdx-soft-input");
        input.setAttribute("placeholder", placeholder != null ? placeholder : "");
        
        Style s = input.getStyle();
        s.setPosition(Style.Position.FIXED);
        s.setBottom(0, Style.Unit.PX);
        s.setLeft(0, Style.Unit.PX);
        
        if (isIPad) {
            s.setWidth(44, Style.Unit.PX);
            s.setHeight(44, Style.Unit.PX);
        } else if (isIOS) {
            s.setWidth(1, Style.Unit.PX);
            s.setHeight(32, Style.Unit.PX);
        } else {
            s.setWidth(48, Style.Unit.PX);
            s.setHeight(48, Style.Unit.PX);
        }
        
        s.setOpacity(0.01);
        s.setZIndex(2147483647);
        s.setProperty("pointerEvents", "auto");
        s.setProperty("fontSize", "16px");
        s.setProperty("color", "transparent");
        s.setProperty("background", "transparent");
        s.setProperty("border", "none");
        s.setProperty("outline", "none");

        input.setAttribute("autocapitalize", "off");
        input.setAttribute("autocorrect", "off");
        input.setAttribute("spellcheck", "false");
        input.setAttribute("autocomplete", "off");
        input.setAttribute("inputmode", "text");
        input.setAttribute("enterkeyhint", "done");
        
        if (isIOS) {
            input.setAttribute("readonly", "readonly");
            removeReadonlyDelayed(input);
        }

        RootPanel.get().getElement().appendChild(input);
        mounted = true;
    }
    
    private static native void removeReadonlyDelayed(InputElement input) /*-{
        setTimeout(function() {
            if (input && input.hasAttribute("readonly")) {
                input.removeAttribute("readonly");
            }
        }, 100);
    }-*/;

    public static void hide() {
        if (!mounted) return;
        blurInput();
    }

    public static boolean isMounted() { 
        return mounted; 
    }

    public static void focus() { 
        if (input != null) focusInputSync(false);
    }
    
    private static native void focusInputSync(boolean isIPad) /*-{
        var input = @com.widedot.calendar.IosKeyboardBridge::input;
        if (input) {
            try {
                if (input.hasAttribute("readonly")) {
                    input.removeAttribute("readonly");
                }
                input.focus();
                if (isIPad && input.parentNode) {
                    input.click();
                    if (input.setSelectionRange) {
                        input.setSelectionRange(0, 0);
                    }
                }
            } catch (e) {
                try {
                    input.focus();
                } catch (e2) {}
            }
        }
    }-*/;
    
    private static native void blurInput() /*-{
        var input = @com.widedot.calendar.IosKeyboardBridge::input;
        if (input) {
            input.blur();
        }
    }-*/;
    
    private static native void forceFocusDelayed() /*-{
        var input = @com.widedot.calendar.IosKeyboardBridge::input;
        if (input) {
            setTimeout(function() { 
                try {
                    input.focus();
                } catch (e) {}
            }, 50);
            setTimeout(function() { 
                try {
                    input.focus();
                } catch (e) {}
            }, 100);
        }
    }-*/;
}


