-- Demo profile only (SPRING_PROFILES_ACTIVE=demo): coach profiles for the demo accounts that identity-service creates.
INSERT INTO coach_profiles (user_id, name, specialty, bio, slots, rating) VALUES
('00000000-0000-4000-8000-000000000101', 'Youssef Amrani', 'Strength & fat loss', 'Powerlifting background, 8 years coaching.', 'Mon, Wed, Fri evenings', 4.9),
('00000000-0000-4000-8000-000000000102', 'Hind Berrada', 'Running & endurance', 'Marathon runner and certified running coach.', 'Weekend mornings', 4.8),
('00000000-0000-4000-8000-000000000103', 'Adam Fassi', 'Beginners & mobility', 'Helps people start training safely.', 'Tue, Thu lunchtime', 4.7)
ON CONFLICT (user_id) DO NOTHING;
