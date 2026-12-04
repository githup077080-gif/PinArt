package com.example.ui

import com.example.data.settings.AppLanguage

data class LocalizedLabels(
    val navHome: String,
    val navExplore: String,
    val navAssets: String,
    val navCreate: String,
    val navGallery: String,
    val navSettings: String,
    val welcomeTitle: String,
    val quickCreate: String,
    val recentProjects: String,
    val popularCategories: String,
    val recentDownloads: String,
    val openStudio: String
)

fun localizedLabels(language: AppLanguage): LocalizedLabels = when (language) {
    AppLanguage.ENGLISH -> LocalizedLabels(
        navHome = "Home",
        navExplore = "Explore",
        navAssets = "Assets",
        navCreate = "Create",
        navGallery = "Gallery",
        navSettings = "Settings",
        welcomeTitle = "PinArt Studio",
        quickCreate = "Generate with PIE",
        recentProjects = "Recent Projects",
        popularCategories = "Popular Categories",
        recentDownloads = "Recent Downloads",
        openStudio = "Open Design Studio"
    )
    AppLanguage.SPANISH -> LocalizedLabels(
        navHome = "Inicio",
        navExplore = "Explorar",
        navAssets = "Recursos",
        navCreate = "Crear",
        navGallery = "Galería",
        navSettings = "Ajustes",
        welcomeTitle = "Estudio PinArt",
        quickCreate = "Generar con PIE",
        recentProjects = "Proyectos Recientes",
        popularCategories = "Categorías Populares",
        recentDownloads = "Descargas Recientes",
        openStudio = "Abrir Estudio"
    )
    AppLanguage.FRENCH -> LocalizedLabels(
        navHome = "Accueil",
        navExplore = "Explorer",
        navAssets = "Ressources",
        navCreate = "Créer",
        navGallery = "Galerie",
        navSettings = "Paramètres",
        welcomeTitle = "Studio PinArt",
        quickCreate = "Générer avec PIE",
        recentProjects = "Projets Récents",
        popularCategories = "Catégories Populaires",
        recentDownloads = "Téléchargements Récents",
        openStudio = "Ouvrir le Studio"
    )
    AppLanguage.GERMAN -> LocalizedLabels(
        navHome = "Start",
        navExplore = "Entdecken",
        navAssets = "Assets",
        navCreate = "Erstellen",
        navGallery = "Galerie",
        navSettings = "Einstellungen",
        welcomeTitle = "PinArt Studio",
        quickCreate = "Mit PIE erstellen",
        recentProjects = "Letzte Projekte",
        popularCategories = "Beliebte Kategorien",
        recentDownloads = "Letzte Downloads",
        openStudio = "Studio öffnen"
    )
    AppLanguage.ARABIC -> LocalizedLabels(
        navHome = "الرئيسية",
        navExplore = "استكشاف",
        navAssets = "الأصول",
        navCreate = "إنشاء",
        navGallery = "المعرض",
        navSettings = "الإعدادات",
        welcomeTitle = "استوديو PinArt",
        quickCreate = "إنشاء عبر PIE",
        recentProjects = "المشاريع الأخيرة",
        popularCategories = "الفئات الشائعة",
        recentDownloads = "التنزيلات الأخيرة",
        openStudio = "فتح استوديو التصميم"
    )
    AppLanguage.PERSIAN -> LocalizedLabels(
        navHome = "خانه",
        navExplore = "کاوش",
        navAssets = "فایل‌ها",
        navCreate = "ساخت",
        navGallery = "گالری",
        navSettings = "تنظیمات",
        welcomeTitle = "استودیو PinArt",
        quickCreate = "ساخت با PIE",
        recentProjects = "پروژه‌های اخیر",
        popularCategories = "دسته‌بندی‌های محبوب",
        recentDownloads = "دانلودهای اخیر",
        openStudio = "باز کردن استودیو"
    )
}
