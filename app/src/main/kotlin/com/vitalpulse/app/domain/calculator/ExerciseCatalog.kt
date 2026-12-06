package com.vitalpulse.app.domain.calculator

import com.vitalpulse.app.domain.model.EquipmentMode
import com.vitalpulse.app.domain.model.ExerciseDefinition
import com.vitalpulse.app.domain.model.ExerciseMuscleGroup

object ExerciseCatalog {

    private fun ex(
        id: String,
        name: String,
        muscle: ExerciseMuscleGroup,
        eq: EquipmentMode,
        compound: Boolean,
        met: Double,
        cue: String,
        unit: String = "reps",
        baseQty: Double = 12.0,
        step: Double = 4.0
    ) = ExerciseDefinition(
        id = id,
        name = name,
        muscleGroup = muscle,
        equipment = eq,
        isCompound = compound,
        metValue = met,
        cueFr = cue,
        defaultUnit = unit,
        baseQuantity = baseQty,
        stepValue = step
    )

    val exercises: List<ExerciseDefinition> = listOf(
        // --- POIDS DU CORPS ---
        ex("bw_pushups", "Pompes classiques", ExerciseMuscleGroup.PECTORAUX, EquipmentMode.BODYWEIGHT, true, 6.0, "Corps gainé, coudes à 45°, poitrine frôle le sol", "reps", 12.0, 4.0),
        ex("bw_incline_pushups", "Pompes mains surélevées", ExerciseMuscleGroup.PECTORAUX, EquipmentMode.BODYWEIGHT, true, 4.8, "Mains sur banc ou table solide, descente contrôlée", "reps", 15.0, 5.0),
        ex("bw_decline_pushups", "Pompes pieds surélevés", ExerciseMuscleGroup.PECTORAUX, EquipmentMode.BODYWEIGHT, true, 6.5, "Pieds sur chaise pour cibler le haut des pectoraux", "reps", 10.0, 3.0),
        ex("bw_diamond_pushups", "Pompes serrées (diamant)", ExerciseMuscleGroup.BRAS, EquipmentMode.BODYWEIGHT, false, 6.0, "Mains proches sous le sternum, extension complète", "reps", 10.0, 3.0),
        ex("bw_dips", "Dips sur barres ou chaise", ExerciseMuscleGroup.PECTORAUX, EquipmentMode.BODYWEIGHT, true, 6.5, "Épaules basses, descente à 90° sans bloquer", "reps", 10.0, 3.0),
        ex("bw_pullups", "Tractions pronation", ExerciseMuscleGroup.DOS, EquipmentMode.BODYWEIGHT, true, 7.5, "Prise largeur d'épaules, menton au-dessus de la barre", "reps", 8.0, 2.0),
        ex("bw_chinups", "Tractions supination (biceps/dos)", ExerciseMuscleGroup.DOS, EquipmentMode.BODYWEIGHT, true, 7.2, "Paumes vers soi, poitrine vers la barre", "reps", 8.0, 2.0),
        ex("bw_inverted_row", "Rowing inversé sous barre/table", ExerciseMuscleGroup.DOS, EquipmentMode.BODYWEIGHT, true, 5.8, "Corps droit, tirez la poitrine vers le support", "reps", 12.0, 4.0),
        ex("bw_pike_pushup", "Pike Push-Ups (épaules)", ExerciseMuscleGroup.EPAULES, EquipmentMode.BODYWEIGHT, true, 6.0, "Bassin haut en V inversé, sommet du crâne vers l'avant", "reps", 10.0, 3.0),
        ex("bw_squat", "Squats poids du corps", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.BODYWEIGHT, true, 5.5, "Talons ancrés, genoux alignés avec les orteils", "reps", 16.0, 5.0),
        ex("bw_bulgarian", "Squats bulgares poids du corps", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.BODYWEIGHT, true, 6.2, "Pied arrière sur chaise, buste légèrement penché", "reps", 10.0, 2.0),
        ex("bw_lunges", "Fentes avant alternées", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.BODYWEIGHT, true, 5.8, "Descente verticale jusqu'à 90° aux deux genoux", "reps", 12.0, 4.0),
        ex("bw_glute_bridge", "Pont fessier au sol (Glute Bridge)", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.BODYWEIGHT, true, 4.5, "Contraction forte des fessiers 1 s en haut", "reps", 16.0, 4.0),
        ex("bw_calf_raise", "Élévations mollets sur marche", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.BODYWEIGHT, false, 3.8, "Amplitude complète talon bas puis pointe haute", "reps", 18.0, 5.0),
        ex("bw_plank", "Gainage planche avant", ExerciseMuscleGroup.ABDOS_GAINAGE, EquipmentMode.BODYWEIGHT, false, 4.0, "Fessiers et abdos contractés, dos neutre", "sec", 45.0, 15.0),
        ex("bw_side_plank", "Planche latérale", ExerciseMuscleGroup.ABDOS_GAINAGE, EquipmentMode.BODYWEIGHT, false, 3.8, "Hanches hautes alignées avec les chevilles", "sec", 35.0, 10.0),
        ex("bw_hollow_hold", "Hollow Hold (gainage creux)", ExerciseMuscleGroup.ABDOS_GAINAGE, EquipmentMode.BODYWEIGHT, false, 4.5, "Bas du dos plaqué au sol en permanence", "sec", 30.0, 10.0),
        ex("bw_mountain_climbers", "Mountain Climbers rythmés", ExerciseMuscleGroup.CARDIO, EquipmentMode.BODYWEIGHT, true, 8.0, "Mains sous les épaules, genoux rapides vers la poitrine", "sec", 40.0, 10.0),
        ex("bw_burpees", "Burpees sans impact brutal", ExerciseMuscleGroup.CARDIO, EquipmentMode.BODYWEIGHT, true, 9.0, "Mouvement fluide, gainage solide à l'extension", "reps", 10.0, 3.0),

        // --- MAISON + HALTERES ---
        ex("db_bench_press", "Développé couché/sol haltères", ExerciseMuscleGroup.PECTORAUX, EquipmentMode.HOME_DUMBBELLS, true, 6.0, "Omoplates serrées, descente contrôlée coudes 45°", "reps", 10.0, 2.0),
        ex("db_incline_press", "Développé incliné haltères", ExerciseMuscleGroup.PECTORAUX, EquipmentMode.HOME_DUMBBELLS, true, 6.0, "Banc à 30°, poussée fluide au-dessus du haut des pecs", "reps", 10.0, 2.0),
        ex("db_flyes", "Écartés haltères", ExerciseMuscleGroup.PECTORAUX, EquipmentMode.HOME_DUMBBELLS, false, 4.8, "Coudes légèrement fléchis, étirement maîtrisé", "reps", 12.0, 2.0),
        ex("db_one_arm_row", "Rowing haltère unilatéral (bûcheron)", ExerciseMuscleGroup.DOS, EquipmentMode.HOME_DUMBBELLS, true, 6.0, "Dos plat, tirez le coude vers la hanche", "reps", 12.0, 2.0),
        ex("db_bent_row", "Rowing buste penché deux haltères", ExerciseMuscleGroup.DOS, EquipmentMode.HOME_DUMBBELLS, true, 6.2, "Buste incliné 45°, abdos gainés, épaules basses", "reps", 10.0, 2.0),
        ex("db_shoulder_press", "Développé militaire haltères", ExerciseMuscleGroup.EPAULES, EquipmentMode.HOME_DUMBBELLS, true, 5.8, "Ne cambrez pas les lombaires, poussée verticale", "reps", 10.0, 2.0),
        ex("db_lateral_raise", "Élévations latérales haltères", ExerciseMuscleGroup.EPAULES, EquipmentMode.HOME_DUMBBELLS, false, 4.2, "Montée contrôlée jusqu'à hauteur d'épaules", "reps", 14.0, 2.0),
        ex("db_rear_delt", "Oiseau buste penché haltères", ExerciseMuscleGroup.EPAULES, EquipmentMode.HOME_DUMBBELLS, false, 4.2, "Cible l'arrière d'épaule et le haut du dos", "reps", 14.0, 2.0),
        ex("db_bicep_curl", "Curl biceps haltères", ExerciseMuscleGroup.BRAS, EquipmentMode.HOME_DUMBBELLS, false, 4.2, "Coudes fixes le long du buste, zéro élan", "reps", 12.0, 2.0),
        ex("db_hammer_curl", "Curl marteau haltères", ExerciseMuscleGroup.BRAS, EquipmentMode.HOME_DUMBBELLS, false, 4.2, "Prise neutre pour brachial et avant-bras", "reps", 12.0, 2.0),
        ex("db_triceps_ext", "Extension triceps nuque haltère", ExerciseMuscleGroup.BRAS, EquipmentMode.HOME_DUMBBELLS, false, 4.2, "Coudes pointés vers le haut, descente lente", "reps", 12.0, 2.0),
        ex("db_goblet_squat", "Goblet Squat avec haltère", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.HOME_DUMBBELLS, true, 6.5, "Haltère collé au torse, buste droit, amplitude propre", "reps", 12.0, 2.0),
        ex("db_rdl", "Soulevé de terre roumain haltères", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.HOME_DUMBBELLS, true, 6.2, "Dos droit, hanches en arrière, étirement ischios", "reps", 10.0, 2.0),
        ex("db_bulgarian", "Squats bulgares avec haltères", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.HOME_DUMBBELLS, true, 6.8, "Tension continue sur quadriceps et grand fessier", "reps", 10.0, 2.0),
        ex("db_lunges", "Fentes marchées avec haltères", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.HOME_DUMBBELLS, true, 6.5, "Pas stables, regard droit devant", "reps", 12.0, 2.0),
        ex("db_hip_thrust", "Hip Thrust haltère sur les hanches", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.HOME_DUMBBELLS, true, 5.5, "Omoplates sur banc, menton rentré, pause 1 s en haut", "reps", 12.0, 2.0),
        ex("db_shrugs", "Haussements d'épaules (Shrugs)", ExerciseMuscleGroup.DOS, EquipmentMode.HOME_DUMBBELLS, false, 4.5, "Montée verticale des épaules sans rouler", "reps", 15.0, 3.0),
        ex("db_russian_twist", "Russian Twist lesté haltère", ExerciseMuscleGroup.ABDOS_GAINAGE, EquipmentMode.HOME_DUMBBELLS, false, 4.8, "Rotation contrôlée du buste pour les obliques", "reps", 16.0, 4.0),

        // --- SALLE & MACHINES ---
        ex("gym_bench_bar", "Développé couché barre", ExerciseMuscleGroup.PECTORAUX, EquipmentMode.GYM_MACHINES, true, 6.5, "Trajectoire en J légère, pieds stables au sol", "reps", 8.0, 2.0),
        ex("gym_chest_machine", "Développé poitrine machine convergente", ExerciseMuscleGroup.PECTORAUX, EquipmentMode.GYM_MACHINES, true, 5.5, "Poussée explosive, retour lent 2-3 s", "reps", 10.0, 2.0),
        ex("gym_pec_deck", "Pec Deck / Écarté poulie vis-à-vis", ExerciseMuscleGroup.PECTORAUX, EquipmentMode.GYM_MACHINES, false, 4.8, "Contraction maximale devant la poitrine", "reps", 12.0, 2.0),
        ex("gym_lat_pulldown", "Tirage vertical poulie haute", ExerciseMuscleGroup.DOS, EquipmentMode.GYM_MACHINES, true, 5.8, "Amenez la barre au haut du torse sans vous cambrer", "reps", 10.0, 2.0),
        ex("gym_cable_row", "Tirage horizontal poulie basse", ExerciseMuscleGroup.DOS, EquipmentMode.GYM_MACHINES, true, 5.8, "Resserrez les omoplates en gardant le buste vertical", "reps", 10.0, 2.0),
        ex("gym_tbar_row", "Rowing T-Bar / Machine guidée dos", ExerciseMuscleGroup.DOS, EquipmentMode.GYM_MACHINES, true, 6.0, "Appui thoracique stable, tirage complet", "reps", 10.0, 2.0),
        ex("gym_shoulder_machine", "Développé épaules machine guidée", ExerciseMuscleGroup.EPAULES, EquipmentMode.GYM_MACHINES, true, 5.5, "Coudes légèrement vers l'avant, amplitude fluide", "reps", 10.0, 2.0),
        ex("gym_cable_lateral", "Élévations latérales poulie basse", ExerciseMuscleGroup.EPAULES, EquipmentMode.GYM_MACHINES, false, 4.4, "Tension constante dès le bas du mouvement", "reps", 14.0, 2.0),
        ex("gym_cable_curl", "Curl biceps poulie basse ou pupitre", ExerciseMuscleGroup.BRAS, EquipmentMode.GYM_MACHINES, false, 4.2, "Phase négative lente, sans balancer le dos", "reps", 12.0, 2.0),
        ex("gym_triceps_pushdown", "Extension triceps poulie haute (corde)", ExerciseMuscleGroup.BRAS, EquipmentMode.GYM_MACHINES, false, 4.3, "Coudes collés au corps, écartez la corde en bas", "reps", 12.0, 2.0),
        ex("gym_leg_press", "Presse à cuisses (Leg Press 45°)", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.GYM_MACHINES, true, 6.8, "Ne verrouillez pas les genoux en haut, bas du dos collé", "reps", 10.0, 2.0),
        ex("gym_squat_bar", "Squat barre ou Hack Squat", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.GYM_MACHINES, true, 7.2, "Gainage abdominal fort, descente parallèle", "reps", 8.0, 2.0),
        ex("gym_leg_ext", "Leg Extension (quadriceps)", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.GYM_MACHINES, false, 4.8, "Contraction 1 s en extension haute", "reps", 12.0, 2.0),
        ex("gym_leg_curl", "Leg Curl assis ou couché (ischios)", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.GYM_MACHINES, false, 4.8, "Hanches plaquées sur le siège, contrôle au retour", "reps", 12.0, 2.0),
        ex("gym_hip_thrust_bar", "Hip Thrust barre ou machine", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.GYM_MACHINES, true, 6.2, "Extension complète des hanches sans cambrer", "reps", 10.0, 2.0),
        ex("gym_crunch_cable", "Crunch à la poulie haute", ExerciseMuscleGroup.ABDOS_GAINAGE, EquipmentMode.GYM_MACHINES, false, 4.5, "Enroulez la colonne vertébrale en expirant", "reps", 15.0, 3.0),
        ex("gym_rower", "Rameur ergonomètre", ExerciseMuscleGroup.CARDIO, EquipmentMode.GYM_MACHINES, true, 8.5, "Poussez d'abord avec les jambes puis tirez les bras", "min", 12.0, 4.0),
        ex("gym_elliptical", "Vélo elliptique / Assault Bike", ExerciseMuscleGroup.CARDIO, EquipmentMode.GYM_MACHINES, true, 8.0, "Cadence régulière en respirant profondément", "min", 15.0, 5.0),
        ex("gym_incline_walk", "Marche rapide tapis incliné (pente 8-12%)", ExerciseMuscleGroup.CARDIO, EquipmentMode.GYM_MACHINES, true, 6.5, "Sans s'accrocher aux poignées, pas soutenu", "min", 20.0, 5.0),

        // --- CARDIO & MOBILITE UNIVERSELS ---
        ex("cardio_jump_rope", "Corde à sauter ou Jumping Jacks", ExerciseMuscleGroup.CARDIO, EquipmentMode.BODYWEIGHT, true, 9.5, "Sauts bas sur l'avant-pied, épaules relâchées", "min", 10.0, 3.0),
        ex("cardio_jog_intervals", "Footing / Fractionné doux extérieur", ExerciseMuscleGroup.CARDIO, EquipmentMode.BODYWEIGHT, true, 8.5, "Alternez 1 min rapide / 1 min marche ou allure constante", "min", 20.0, 5.0),
        ex("cardio_brisk_walk", "Marche active soutenue", ExerciseMuscleGroup.CARDIO, EquipmentMode.BODYWEIGHT, true, 4.8, "Bras dynamiques, rythme 6 km/h environ", "min", 25.0, 5.0),
        ex("cardio_shadow", "Shadow boxing cardio", ExerciseMuscleGroup.CARDIO, EquipmentMode.BODYWEIGHT, true, 7.5, "Enchaînements dynamiques garde haute", "min", 10.0, 2.0),
        ex("mob_hip_flexor", "Étirement fléchisseurs de hanche (fente basse)", ExerciseMuscleGroup.MOBILITE, EquipmentMode.BODYWEIGHT, false, 2.5, "Respirez lentement 45 s par côté sans forcer", "sec", 60.0, 15.0),
        ex("mob_thoracic", "Rotations thoraciques & ouverture dos", ExerciseMuscleGroup.MOBILITE, EquipmentMode.BODYWEIGHT, false, 2.5, "À quatre pattes, ouvrez le bras vers le plafond", "reps", 12.0, 2.0),
        ex("mob_cat_cow", "Mobilité colonne (Chat-Vache)", ExerciseMuscleGroup.MOBILITE, EquipmentMode.BODYWEIGHT, false, 2.3, "Synchronisez inspiration/extension et expiration/flexion", "reps", 12.0, 4.0),
        ex("mob_pec_wall", "Ouverture pectoraux & épaules", ExerciseMuscleGroup.MOBILITE, EquipmentMode.BODYWEIGHT, false, 2.3, "Avant-bras contre un encadrement de porte", "sec", 45.0, 15.0),
        ex("mob_hamstring", "Étirement ischios & mollets", ExerciseMuscleGroup.MOBILITE, EquipmentMode.BODYWEIGHT, false, 2.5, "Dos droit en penchant le buste vers la jambe tendue", "sec", 60.0, 15.0),

        // --- VARIANTES AVANCEES, GAINAGE & HIIT ---
        ex("bw_archer_pushups", "Pompes asymétriques (Archer)", ExerciseMuscleGroup.PECTORAUX, EquipmentMode.BODYWEIGHT, true, 6.8, "Un bras tendu sur le côté, chargez un côté à la fois", "reps", 8.0, 2.0),
        ex("bw_australian_chin", "Tractions australiennes prise supination", ExerciseMuscleGroup.DOS, EquipmentMode.BODYWEIGHT, true, 5.8, "Tirez le sternum sous la barre, biceps engagés", "reps", 12.0, 3.0),
        ex("bw_superman", "Superman lombaires & chaîne postérieure", ExerciseMuscleGroup.DOS, EquipmentMode.BODYWEIGHT, false, 3.5, "Décollez buste et cuisses en gardant la nuque neutre", "reps", 15.0, 3.0),
        ex("bw_step_ups", "Montées sur banc / marche (Step-Ups)", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.BODYWEIGHT, true, 6.0, "Poussez dans le talon du pied surélevé sans élan arrière", "reps", 12.0, 2.0),
        ex("bw_single_glute_bridge", "Pont fessier unilatéral au sol", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.BODYWEIGHT, false, 4.8, "Gardez le bassin parallèle sans vriller", "reps", 12.0, 2.0),
        ex("bw_wall_sit", "Chaise contre le mur (isométrie quadriceps)", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.BODYWEIGHT, false, 4.8, "Cuisses parallèles au sol, dos plaqué au mur", "sec", 45.0, 15.0),
        ex("bw_bicycle_crunch", "Crunch bicyclette (obliques)", ExerciseMuscleGroup.ABDOS_GAINAGE, EquipmentMode.BODYWEIGHT, false, 4.5, "Rotation lente des épaules vers le genou opposé", "reps", 20.0, 4.0),
        ex("bw_leg_raises", "Relevés de jambes allongé ou suspendu", ExerciseMuscleGroup.ABDOS_GAINAGE, EquipmentMode.BODYWEIGHT, false, 5.2, "Bas du dos collé au sol ou bassin contrôlé à la descente", "reps", 12.0, 2.0),
        ex("bw_bear_crawl", "Gainage actif & marche de l'ours", ExerciseMuscleGroup.ABDOS_GAINAGE, EquipmentMode.BODYWEIGHT, true, 7.0, "Genoux à 2 cm du sol, dos plat, pas coordonnés", "sec", 30.0, 10.0),
        ex("db_arnold_press", "Développé Arnold haltères", ExerciseMuscleGroup.EPAULES, EquipmentMode.HOME_DUMBBELLS, true, 5.8, "Rotation fluide des poignets durant la poussée verticale", "reps", 10.0, 2.0),
        ex("db_concentration_curl", "Curl concentré assis haltère", ExerciseMuscleGroup.BRAS, EquipmentMode.HOME_DUMBBELLS, false, 4.0, "Coude calé contre l'intérieur de la cuisse, zéro élan", "reps", 12.0, 2.0),
        ex("db_skullcrusher", "Barre / Haltères au front (Triceps)", ExerciseMuscleGroup.BRAS, EquipmentMode.HOME_DUMBBELLS, false, 4.4, "Coudes fixes pointés au plafond, descendez côté tempes", "reps", 12.0, 2.0),
        ex("db_swing", "Swing explosif à un haltère (Hanches/Cardio)", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.HOME_DUMBBELLS, true, 8.2, "Impulsion des hanches, bras simplement tendeurs", "reps", 15.0, 3.0),
        ex("db_farmer_walk", "Marche du fermier avec haltères lourds", ExerciseMuscleGroup.DOS, EquipmentMode.HOME_DUMBBELLS, true, 6.0, "Épaules basses et tirées en arrière, tronc gainé", "sec", 40.0, 10.0),
        ex("db_calf_single", "Mollets debout lesté haltère (1 jambe)", ExerciseMuscleGroup.JAMBES_FESSIERS, EquipmentMode.HOME_DUMBBELLS, false, 4.0, "Marque 1 s d'arrêt en bas pour couper l'effet rebond", "reps", 14.0, 2.0),
        ex("gym_incline_bar", "Développé incliné barre / Smith", ExerciseMuscleGroup.PECTORAUX, EquipmentMode.GYM_MACHINES, true, 6.4, "Banc à 30°, descendez vers le haut des pectoraux", "reps", 8.0, 2.0),
        ex("gym_deadlift_bar", "Soulevé de terre classique barre", ExerciseMuscleGroup.DOS, EquipmentMode.GYM_MACHINES, true, 7.8, "Barre collée aux tibias, verrouillage par extension de hanches", "reps", 6.0, 2.0),
        ex("gym_face_pull", "Face Pull poulie haute (corde)", ExerciseMuscleGroup.EPAULES, EquipmentMode.GYM_MACHINES, false, 4.5, "Tirez les mains vers les oreilles, coudes hauts pour la posture", "reps", 15.0, 3.0),
        ex("gym_ez_curl", "Curl barre EZ pupitre (Larry Scott)", ExerciseMuscleGroup.BRAS, EquipmentMode.GYM_MACHINES, false, 4.4, "Descente lente sur 3 s sans décoller les aisselles", "reps", 10.0, 2.0),
        ex("gym_ab_wheel", "Roue abdominale (Ab Wheel) ou relevés de genoux chaise romaine", ExerciseMuscleGroup.ABDOS_GAINAGE, EquipmentMode.GYM_MACHINES, false, 5.5, "Bassins rétrovertis, arrêtez avant que le bas du dos ne creuse", "reps", 10.0, 2.0),
        ex("gym_stairmaster", "Escalier mécanique (StairMaster)", ExerciseMuscleGroup.CARDIO, EquipmentMode.GYM_MACHINES, true, 8.8, "Poussée franche sur les talons sans s'écraser sur les rampes", "min", 15.0, 5.0),
        ex("mob_ankle_wall", "Mobilité cheville & flexion genou", ExerciseMuscleGroup.MOBILITE, EquipmentMode.BODYWEIGHT, false, 2.2, "Amenez le genou vers le mur en gardant le talon posé", "reps", 12.0, 2.0)
    )
}
