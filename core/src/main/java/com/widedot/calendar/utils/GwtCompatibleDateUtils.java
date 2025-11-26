package com.widedot.calendar.utils;

/**
 * Classe utilitaire pour la manipulation des dates compatible avec GWT
 * Remplace java.util.Calendar qui n'est pas supporté par GWT
 */
public class GwtCompatibleDateUtils {
    
    // Nombre de millisecondes par jour
    private static final long MS_PER_DAY = 24 * 60 * 60 * 1000L;
    
    // Jours par mois (non bissextile)
    private static final int[] DAYS_IN_MONTH = {31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31};
    
    /**
     * Vérifie si une année est bissextile
     * @param year L'année à vérifier
     * @return true si l'année est bissextile, false sinon
     */
    public static boolean isLeapYear(int year) {
        return (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0);
    }
    
    /**
     * Obtient le nombre de jours dans un mois donné
     * @param month Le mois (0-11, où 0 = janvier, 11 = décembre)
     * @param year L'année (pour déterminer si février a 29 jours)
     * @return Le nombre de jours dans le mois
     */
    public static int getDaysInMonth(int month, int year) {
        if (month == 1 && isLeapYear(year)) {
            return 29; // Février en année bissextile
        }
        if (month >= 0 && month < 12) {
            return DAYS_IN_MONTH[month];
        }
        return 31; // Valeur par défaut
    }
    
    /**
     * Obtient l'année à partir d'un timestamp en millisecondes
     * @param timestamp Le timestamp en millisecondes depuis l'époque Unix
     * @return L'année
     */
    public static int getYear(long timestamp) {
        // Approche basée sur la date de référence : 1er janvier 1970 00:00:00 UTC
        int baseYear = 1970;
        
        // Calculer le nombre de jours depuis l'époque
        long daysSinceEpoch = timestamp / MS_PER_DAY;
        
        // Approximer l'année en utilisant une moyenne de 365.25 jours par an
        int approximateYear = baseYear + (int)(daysSinceEpoch / 365.25);
        
        // Ajuster pour trouver la bonne année
        int year = approximateYear;
        long yearStart = getYearStartTimestamp(year);
        
        // Si le timestamp est avant le début de l'année, décrémenter
        while (timestamp < yearStart) {
            year--;
            yearStart = getYearStartTimestamp(year);
        }
        
        // Si le timestamp est après la fin de l'année, incrémenter
        long yearEnd = getYearEndTimestamp(year);
        while (timestamp >= yearEnd) {
            year++;
            yearEnd = getYearEndTimestamp(year);
        }
        
        return year;
    }
    
    /**
     * Obtient le timestamp du début d'une année
     * @param year L'année
     * @return Le timestamp du 1er janvier de cette année à 00:00:00 UTC
     */
    private static long getYearStartTimestamp(int year) {
        // Timestamp de référence : 1er janvier 1970 00:00:00 UTC
        long baseTimestamp = 0L;
        int baseYear = 1970;
        
        long timestamp = baseTimestamp;
        
        // Ajouter les années complètes
        if (year > baseYear) {
            for (int y = baseYear; y < year; y++) {
                timestamp += (isLeapYear(y) ? 366 : 365) * MS_PER_DAY;
            }
        } else if (year < baseYear) {
            for (int y = year; y < baseYear; y++) {
                timestamp -= (isLeapYear(y) ? 366 : 365) * MS_PER_DAY;
            }
        }
        
        return timestamp;
    }
    
    /**
     * Obtient le timestamp de la fin d'une année (début de l'année suivante)
     * @param year L'année
     * @return Le timestamp du 1er janvier de l'année suivante à 00:00:00 UTC
     */
    private static long getYearEndTimestamp(int year) {
        return getYearStartTimestamp(year + 1);
    }
    
    /**
     * Obtient le mois (0-11) à partir d'un timestamp en millisecondes
     * @param timestamp Le timestamp en millisecondes depuis l'époque Unix
     * @return Le mois (0 = janvier, 11 = décembre)
     */
    public static int getMonth(long timestamp) {
        int year = getYear(timestamp);
        long yearStart = getYearStartTimestamp(year);
        long daysSinceYearStart = (timestamp - yearStart) / MS_PER_DAY;
        
        int month = 0;
        long daysAccumulated = 0;
        
        for (int m = 0; m < 12; m++) {
            int daysInMonth = getDaysInMonth(m, year);
            if (daysAccumulated + daysInMonth <= daysSinceYearStart) {
                daysAccumulated += daysInMonth;
            } else {
                month = m;
                break;
            }
        }
        
        return month;
    }
    
    /**
     * Obtient le jour du mois (1-31) à partir d'un timestamp en millisecondes
     * @param timestamp Le timestamp en millisecondes depuis l'époque Unix
     * @return Le jour du mois (1-31)
     */
    public static int getDayOfMonth(long timestamp) {
        int year = getYear(timestamp);
        int month = getMonth(timestamp);
        long yearStart = getYearStartTimestamp(year);
        
        // Calculer le nombre de jours depuis le début de l'année jusqu'au début du mois
        long daysSinceYearStart = (timestamp - yearStart) / MS_PER_DAY;
        long daysToMonthStart = 0;
        for (int m = 0; m < month; m++) {
            daysToMonthStart += getDaysInMonth(m, year);
        }
        
        // Le jour du mois est la différence
        int dayOfMonth = (int)(daysSinceYearStart - daysToMonthStart) + 1;
        return dayOfMonth;
    }
    
    /**
     * Crée un timestamp à partir d'une date donnée
     * @param year L'année
     * @param month Le mois (0-11, où 0 = janvier, 11 = décembre)
     * @param day Le jour du mois (1-31)
     * @return Le timestamp en millisecondes
     */
    public static long createTimestamp(int year, int month, int day) {
        long timestamp = getYearStartTimestamp(year);
        
        // Ajouter les jours des mois précédents
        for (int m = 0; m < month; m++) {
            timestamp += getDaysInMonth(m, year) * MS_PER_DAY;
        }
        
        // Ajouter les jours du mois actuel (moins 1 car on commence au jour 1)
        timestamp += (day - 1) * MS_PER_DAY;
        
        return timestamp;
    }
}

