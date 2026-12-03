-- ============================================================================
-- EduEvent - Seed initial categories and default system settings
-- ============================================================================

INSERT INTO event_categories (name, description) VALUES
    ('Wykład', 'Otwarte wykłady akademickie i gościnne'),
    ('Warsztat', 'Zajęcia praktyczne w mniejszych grupach'),
    ('Konferencja', 'Konferencje i sympozja naukowe'),
    ('Seminarium', 'Seminaria wydziałowe i badawcze'),
    ('Koło naukowe', 'Spotkania i prezentacje studenckich kół naukowych'),
    ('Webinar', 'Wydarzenia edukacyjne prowadzone w formule online')
ON CONFLICT (name) DO NOTHING;

INSERT INTO system_settings (setting_key, setting_value, description) VALUES
    ('event.reminder.hours_before', '24', 'Liczba godzin przed wydarzeniem, na ile wysyłane jest przypomnienie'),
    ('registration.waitlist.enabled', 'true', 'Czy lista rezerwowa jest domyślnie włączona dla wydarzeń'),
    ('system.public_catalog.enabled', 'true', 'Czy Gość (niezalogowany) może przeglądać publiczną listę wydarzeń')
ON CONFLICT (setting_key) DO NOTHING;
