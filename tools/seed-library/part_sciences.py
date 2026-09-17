# -*- coding: utf-8 -*-
"""Physique, Chimie, Biologie."""
from common import course, chapter, p, h, ul, quote, code, link

COURSES = [

    # ─────────────────────────── Physique ───────────────────────────

    course(
        'mecanique-mouvement-et-forces',
        'Mécanique : mouvement et forces',
        "Décrire un mouvement, puis expliquer ce qui le provoque. Les trois lois de Newton "
        "et ce qu'elles disent d'une moto qui freine.",
        'Physique', 'HIGH_SCHOOL',

        chapter('cinematique', 'Décrire un mouvement',
            p("La cinématique décrit **comment** un objet bouge, sans se demander pourquoi. "
              "Trois grandeurs suffisent : la position, la vitesse et l'accélération, chacune "
              "étant la variation de la précédente."),
            code("vitesse moyenne     v = distance / durée          (m/s)\n"
                 "accélération        a = variation de vitesse / durée  (m/s²)\n\n"
                 "Mouvement uniformément accéléré, départ à l'arrêt :\n"
                 "v = a·t            d = ½·a·t²"),
            p("Un point de vocabulaire qui compte : la vitesse est une **grandeur vectorielle**. "
              "Une voiture qui prend un virage à 40 km/h constante change de vitesse, parce "
              "qu'elle change de direction — donc elle accélère, au sens physique du terme. "
              "C'est ce qui vous pousse vers l'extérieur du virage."),
            ul("Tout mouvement se décrit **par rapport à un référentiel** : assis dans un car, vous êtes immobile pour votre voisin et rapide pour un piéton",
               "1 m/s = 3,6 km/h — le facteur à ne jamais oublier dans un exercice"),
        ),

        chapter('newton', 'Les lois de Newton',
            p("Newton relie le mouvement à ses causes en trois énoncés qui tiennent en quelques "
              "lignes et décrivent l'essentiel du monde à notre échelle."),
            ul("**Première loi (inertie)** : sans force résultante, un corps garde sa vitesse — "
               "immobile il reste immobile, en mouvement il continue tout droit",
               "**Deuxième loi** : `F = m·a`. Une force imprime une accélération d'autant plus "
               "faible que la masse est grande",
               "**Troisième loi (actions réciproques)** : toute force exercée s'accompagne d'une "
               "force égale et opposée"),
            p("La première loi heurte l'intuition, parce que sur Terre tout finit par s'arrêter. "
              "Ce n'est pas une propriété du mouvement, c'est le frottement — une force, qu'on "
              "avait simplement oublié de compter."),
            p("La troisième explique la marche : votre pied pousse le sol vers l'arrière, le sol "
              "vous pousse vers l'avant. Sur un sol trop glissant, la force de réaction manque "
              "et vous n'avancez pas."),
        ),

        chapter('applications', 'Poids, frottement, distance de freinage',
            p("Le **poids** est une force, la **masse** une quantité de matière. Un sac de 10 kg "
              "a la même masse partout dans l'univers, mais son poids change avec la gravité : "
              "`P = m·g`, avec g ≈ 9,8 N/kg sur Terre."),
            p("Application qui sauve des vies : la distance de freinage. L'énergie cinétique "
              "vaut `½mv²` — elle croît avec le **carré** de la vitesse."),
            code("Distance de freinage à 40 km/h  : d\n"
                 "Distance de freinage à 80 km/h  : 4 × d\n"
                 "(vitesse doublée -> énergie quadruplée)"),
            p("Doubler la vitesse ne double pas la distance d'arrêt, elle la **quadruple**. "
              "Et cela s'ajoute au temps de réaction, pendant lequel le véhicule ne ralentit "
              "pas du tout. C'est le raisonnement physique derrière chaque limitation de vitesse."),
        ),
    ),

    course(
        'electricite-de-base',
        'Électricité de base',
        "Tension, intensité, résistance et puissance : lire un circuit, calculer une "
        "consommation, comprendre pourquoi un fusible saute.",
        'Physique', 'HIGH_SCHOOL',

        chapter('grandeurs', 'Les grandeurs électriques',
            p("Trois grandeurs décrivent un circuit, et l'analogie hydraulique aide à ne pas les "
              "confondre : imaginez un tuyau d'eau."),
            ul("La **tension** U (volts) est la pression qui pousse — la hauteur du château d'eau",
               "L'**intensité** I (ampères) est le débit qui passe — les litres par seconde",
               "La **résistance** R (ohms) est l'étroitesse du tuyau — ce qui freine le passage"),
            code("Loi d'Ohm :   U = R × I\n\n"
                 "Un appareil de 12 V traversé par 0,5 A :\n"
                 "R = U / I = 12 / 0,5 = 24 Ω"),
            p("Une conséquence directe : à tension fixée, plus la résistance est faible, plus "
              "l'intensité est grande. Un court-circuit est une résistance quasi nulle, donc "
              "une intensité énorme — et c'est exactement ce qui fait fondre un fil ou déclenche "
              "un incendie."),
        ),

        chapter('circuits', 'Série et parallèle',
            p("Deux façons de brancher, deux comportements opposés."),
            ul("En **série**, le courant n'a qu'un chemin : la même intensité traverse tout, les "
               "tensions s'additionnent, les résistances s'additionnent",
               "En **parallèle**, le courant se partage : la tension est la même partout, les "
               "intensités s'additionnent"),
            p("C'est pourquoi l'installation d'une maison est en parallèle. En série, éteindre "
              "une lampe couperait tout le circuit — et chaque appareil ajouté réduirait la "
              "tension disponible pour les autres. C'est aussi pourquoi une vieille guirlande "
              "en série s'éteint entièrement quand une seule ampoule grille."),
            code("Série     : R = R1 + R2 + R3\n"
                 "Parallèle : 1/R = 1/R1 + 1/R2 + 1/R3"),
        ),

        chapter('puissance', 'Puissance et consommation',
            p("La puissance mesure l'énergie consommée par seconde : `P = U × I`, en watts. "
              "L'énergie facturée, elle, est une puissance multipliée par une durée, comptée "
              "en kilowattheures."),
            code("Un fer à repasser de 1 000 W utilisé 2 h par jour :\n"
                 "E = 1 kW × 2 h = 2 kWh par jour\n"
                 "  = 60 kWh par mois"),
            p("Ce calcul explique une chose contre-intuitive : ce sont les appareils qui "
              "**chauffent** qui coûtent cher, pas ceux qui restent allumés longtemps. Un fer, "
              "un chauffe-eau ou une plaque consomment en une heure ce qu'une ampoule LED "
              "consomme en une semaine."),
            ul("Un **fusible** ou un disjoncteur coupe quand l'intensité dépasse un seuil — c'est une protection, pas une panne",
               "Un **groupe électrogène** a une puissance maximale : additionnez les watts avant de tout brancher",
               "Une **rallonge** sous-dimensionnée chauffe, parce qu'elle a une résistance non nulle"),
        ),
    ),

    course(
        'energie-et-puissance',
        'Énergie, chaleur et lumière',
        "Les formes d'énergie, leurs conversions, et pourquoi on ne peut jamais tout "
        "récupérer. Avec un détour par le solaire.",
        'Physique', 'MIDDLE_SCHOOL',

        chapter('formes', "Les formes d'énergie",
            p("L'énergie ne se crée pas et ne disparaît pas : elle **change de forme**. C'est le "
              "principe de conservation, et c'est l'une des lois les plus solides de la physique."),
            ul("**Cinétique** : celle d'un objet en mouvement",
               "**Potentielle** : celle d'un objet en hauteur, ou d'un ressort comprimé",
               "**Thermique** : l'agitation des particules — ce qu'on appelle la chaleur",
               "**Chimique** : stockée dans les liaisons — un aliment, du carburant, une pile",
               "**Électrique**, **lumineuse**, **sonore**"),
            p("Une chaîne typique : le soleil (lumineuse) fait pousser une plante (chimique), "
              "que l'on mange (chimique), ce qui permet de pédaler (cinétique), ce qui allume "
              "une dynamo (électrique), qui éclaire une lampe (lumineuse). L'énergie a fait "
              "cinq conversions sans jamais augmenter."),
        ),

        chapter('rendement', 'Rendement et pertes',
            p("À chaque conversion, une partie de l'énergie part en chaleur. Le **rendement** "
              "est la fraction utile : `rendement = énergie utile / énergie fournie`."),
            code("Ampoule à incandescence : ~5 % de lumière, 95 % de chaleur\n"
                 "Ampoule LED             : ~40 % de lumière\n"
                 "Moteur thermique        : ~30 %\n"
                 "Moteur électrique       : ~90 %"),
            p("Une ampoule à filament est donc, littéralement, un petit chauffage qui éclaire "
              "un peu au passage. Remplacer l'éclairage d'une maison par des LED divise la "
              "consommation d'éclairage par huit environ, pour la même lumière."),
            quote("Aucune machine n'atteint 100 %. Une partie de l'énergie se dégrade "
                  "inévitablement en chaleur diffuse, inutilisable : c'est le deuxième "
                  "principe de la thermodynamique."),
        ),

        chapter('solaire', "L'énergie solaire",
            p("Le rayonnement solaire apporte environ 1 000 W par mètre carré au sol par temps "
              "clair. En Afrique de l'Ouest, l'ensoleillement représente l'équivalent de cinq à "
              "six heures de plein soleil par jour en moyenne annuelle."),
            code("Panneau de 300 W, rendement système ~75 %, 5 h équivalentes :\n"
                 "E = 300 × 5 × 0,75 ≈ 1 125 Wh ≈ 1,1 kWh par jour"),
            p("Soit de quoi alimenter quelques lampes LED, un ventilateur et la recharge de "
              "téléphones — mais pas un fer à repasser. Dimensionner une installation commence "
              "toujours par lister les appareils et leurs heures d'usage, jamais par choisir "
              "un panneau."),
            ul("Un panneau produit moins s'il est chaud, poussiéreux ou partiellement ombragé",
               "Une batterie stocke pour la nuit et double souvent le coût de l'installation",
               "L'orientation et l'inclinaison changent le rendement de plusieurs dizaines de pour cent"),
        ),
    ),

    # ──────────────────────────── Chimie ────────────────────────────

    course(
        'atomes-et-molecules',
        'Atomes, molécules et classification',
        "De quoi la matière est faite, comment lire le tableau périodique, et pourquoi "
        "les atomes se lient entre eux.",
        'Chimie', 'HIGH_SCHOOL',

        chapter('atome', "L'atome",
            p("Un atome est constitué d'un noyau — **protons** (charge +) et **neutrons** "
              "(neutres) — entouré d'**électrons** (charge −). L'atome entier est neutre : "
              "autant de protons que d'électrons."),
            ul("Le **numéro atomique** Z est le nombre de protons, et il définit l'élément",
               "Le **nombre de masse** A compte protons + neutrons",
               "Deux **isotopes** ont le même Z mais des A différents"),
            p("Une image aide à saisir les échelles : si le noyau avait la taille d'une bille "
              "posée au centre d'un stade, les électrons circuleraient dans les gradins. La "
              "matière est donc essentiellement du **vide** — ce qui la rend solide, ce sont les "
              "forces électriques, pas la matière elle-même."),
        ),

        chapter('classification', 'Le tableau périodique',
            p("Mendeleïev a rangé les éléments par masse croissante et a remarqué que leurs "
              "propriétés revenaient périodiquement. Il a laissé des cases vides en prédisant "
              "des éléments inconnus — qu'on a trouvés ensuite, avec les propriétés annoncées. "
              "C'est l'une des plus belles réussites prédictives de la science."),
            ul("Une **colonne** (famille) rassemble des éléments de propriétés voisines, "
               "parce qu'ils ont le même nombre d'électrons sur leur couche externe",
               "Une **ligne** (période) correspond à une couche électronique",
               "Les **gaz nobles**, à droite, ont leur couche externe pleine — d'où leur inertie chimique"),
            p("Toute la chimie tient dans cette dernière ligne : les atomes réagissent pour "
              "**compléter leur couche externe**. La règle de l'octet — huit électrons sur la "
              "couche externe — explique la quasi-totalité des liaisons courantes."),
        ),

        chapter('liaisons', 'Les liaisons chimiques',
            p("Deux grandes façons de compléter sa couche externe, donc deux grands types de liaison."),
            ul("**Liaison ionique** : un atome cède un ou plusieurs électrons, l'autre les "
               "capte ; les ions de charges opposées s'attirent. Le sel, `NaCl`, en est l'exemple",
               "**Liaison covalente** : deux atomes **partagent** une paire d'électrons. L'eau, "
               "`H₂O`, et presque toute la chimie du vivant"),
            p("Les propriétés suivent le type de liaison. Les composés ioniques sont solides, à "
              "point de fusion élevé, et conduisent le courant une fois dissous — parce que "
              "les ions deviennent libres de circuler. Les composés covalents sont souvent "
              "volatils et isolants."),
            p("L'eau mérite un mot à part : sa molécule est **coudée** et ses charges mal "
              "réparties, ce qui en fait un solvant remarquable. C'est la raison pour laquelle "
              "elle dissout le sel, le sucre — et pourquoi elle est le milieu de toute vie connue."),
        ),
    ),

    course(
        'reactions-chimiques-et-equilibres',
        'Réactions chimiques',
        "Équilibrer une équation, suivre une transformation, comprendre les acides et "
        "les bases — et ce qui se passe vraiment quand quelque chose brûle ou rouille.",
        'Chimie', 'HIGH_SCHOOL',

        chapter('equations', 'Écrire et équilibrer',
            p("Une réaction chimique réarrange des atomes ; elle n'en crée ni n'en détruit "
              "aucun. Cette conservation, énoncée par Lavoisier, est la raison pour laquelle "
              "on **équilibre** les équations."),
            code("Combustion du méthane :\n"
                 "CH₄ + 2 O₂  ->  CO₂ + 2 H₂O\n\n"
                 "Vérification :\n"
                 "C : 1 à gauche, 1 à droite\n"
                 "H : 4 à gauche, 4 à droite\n"
                 "O : 4 à gauche, 4 à droite  ✓"),
            p("On ajuste uniquement les **coefficients** devant les formules, jamais les indices "
              "à l'intérieur. Écrire `CO` au lieu de `CO₂` pour équilibrer plus vite ne "
              "rééquilibre pas l'équation : cela change la substance, et le monoxyde de carbone "
              "est un gaz mortel là où le dioxyde ne l'est pas."),
        ),

        chapter('transformations', 'Reconnaître une transformation',
            p("Une transformation chimique produit une substance **nouvelle** ; une "
              "transformation physique change seulement l'état ou la forme."),
            ul("Faire fondre de la glace : physique — c'est toujours de l'eau",
               "Faire brûler du bois : chimique — on obtient du gaz et des cendres, irréversiblement",
               "Dissoudre du sucre : physique — il est récupérable par évaporation",
               "Faire rouiller du fer : chimique — le fer se combine à l'oxygène"),
            p("Les signes qui trahissent une réaction chimique : dégagement de gaz, changement "
              "de couleur durable, formation d'un solide dans un liquide clair, dégagement ou "
              "absorption notable de chaleur."),
        ),

        chapter('acides-bases', 'Acides, bases et pH',
            p("Le **pH** mesure l'acidité sur une échelle de 0 à 14 : en dessous de 7 acide, "
              "7 neutre, au-dessus basique. L'échelle est **logarithmique**, ce qu'on oublie "
              "souvent : chaque unité représente un facteur dix."),
            code("pH 3 est 10 fois plus acide que pH 4\n"
                 "        et 1 000 fois plus acide que pH 6"),
            ul("Acides courants : jus de citron (≈2), vinaigre (≈3), suc gastrique (≈1,5)",
               "Neutre : eau pure (7)",
               "Bases courantes : bicarbonate (≈8,3), savon (≈10), soude caustique (≈14)"),
            p("Un acide et une base se neutralisent en donnant un sel et de l'eau — la raison "
              "pour laquelle le bicarbonate calme une remontée acide. Et une raison de prudence : "
              "**ne jamais mélanger des produits ménagers**. Eau de Javel et détartrant "
              "produisent du chlore gazeux, toxique, dans une cuisine fermée."),
        ),
    ),

    # ─────────────────────────── Biologie ───────────────────────────

    course(
        'introduction-a-la-biologie',
        'Introduction à la biologie',
        "La cellule, l'énergie du vivant et l'hérédité : les trois idées sur lesquelles "
        "repose la biologie moderne.",
        'Biologie', 'UNIVERSITY',

        chapter('cellule', 'La cellule',
            p("Tout être vivant est fait de cellules, et toute cellule provient d'une cellule "
              "préexistante. Cette **théorie cellulaire** est le socle de la discipline : elle "
              "a mis fin à l'idée de génération spontanée."),
            ul("Les **procaryotes** (bactéries) n'ont pas de noyau : leur ADN flotte dans le cytoplasme",
               "Les **eucaryotes** (nous, les plantes, les champignons) enferment leur ADN dans un noyau",
               "La **membrane** contrôle les échanges — elle choisit ce qui entre et ce qui sort",
               "Les **mitochondries** produisent l'énergie ; les **chloroplastes**, chez les plantes, captent la lumière"),
            p("Un détail qui n'en est pas un : les mitochondries possèdent leur propre ADN, "
              "distinct de celui du noyau. Elles descendent probablement de bactéries "
              "absorbées par une cellule ancestrale il y a près de deux milliards d'années, et "
              "jamais digérées. C'est la théorie endosymbiotique."),
        ),

        chapter('energie', "L'énergie du vivant",
            p("Deux réactions complémentaires font circuler l'énergie dans la biosphère, et "
              "l'une est presque l'inverse de l'autre."),
            code("Photosynthèse :\n"
                 "6 CO₂ + 6 H₂O + lumière  ->  C₆H₁₂O₆ + 6 O₂\n\n"
                 "Respiration cellulaire :\n"
                 "C₆H₁₂O₆ + 6 O₂  ->  6 CO₂ + 6 H₂O + énergie (ATP)"),
            p("Les plantes captent l'énergie lumineuse et la stockent sous forme chimique ; tous "
              "les êtres vivants, plantes comprises, la libèrent par respiration. L'oxygène que "
              "nous respirons est un **déchet** de la photosynthèse — un déchet qui a transformé "
              "l'atmosphère terrestre et rendu possible la vie complexe."),
            p("L'**ATP** est la monnaie énergétique de la cellule : une molécule que l'on fabrique "
              "et dépense en permanence. Un adulte en recycle chaque jour une masse comparable "
              "à son propre poids."),
        ),

        chapter('heredite', "L'hérédité",
            p("L'**ADN** est une molécule en double hélice dont la séquence code les protéines. "
              "Un **gène** est un segment porteur d'une instruction ; l'ensemble forme le **génome**."),
            ul("Quatre bases seulement : A, T, G, C — A s'apparie toujours avec T, G avec C",
               "Cet appariement strict permet la **réplication** : chaque brin sert de modèle à l'autre",
               "**Transcription** puis **traduction** mènent du gène à la protéine"),
            p("Les lois de Mendel décrivent la transmission bien avant qu'on sache ce qu'était "
              "un gène. Un caractère **dominant** s'exprime avec une seule copie ; un caractère "
              "**récessif** exige les deux. C'est pourquoi deux parents porteurs sains peuvent "
              "avoir un enfant atteint — chacun transmet la copie récessive."),
            p("Cas concret en Afrique de l'Ouest : la **drépanocytose**. Deux copies du gène "
              "donnent la maladie ; une seule copie protège partiellement du paludisme. C'est "
              "cet avantage qui explique la fréquence élevée du gène dans les régions où le "
              "paludisme est endémique."),
        ),
    ),

    course(
        'corps-humain-et-sante',
        'Le corps humain et la santé',
        "Digestion, circulation, respiration, immunité : comment le corps fonctionne et "
        "ce que les gestes quotidiens y changent.",
        'Biologie', 'MIDDLE_SCHOOL',

        chapter('digestion', 'Digestion et nutrition',
            p("Digérer, c'est découper les aliments en molécules assez petites pour traverser "
              "la paroi de l'intestin et rejoindre le sang. Le travail commence dans la bouche "
              "et se termine dans l'intestin grêle."),
            ul("Les **glucides** fournissent l'énergie immédiate : céréales, tubercules, fruits",
               "Les **protéines** construisent et réparent : poisson, viande, œufs, haricots, arachide",
               "Les **lipides** stockent l'énergie et composent les membranes",
               "Les **vitamines** et **minéraux** n'apportent pas d'énergie mais rendent les réactions possibles"),
            p("Un repas équilibré associe les trois familles. Les protéines végétales — niébé, "
              "arachide, soja — complètent très bien les céréales : associées, elles fournissent "
              "l'ensemble des acides aminés essentiels, ce qu'aucune des deux ne fait seule."),
        ),

        chapter('circulation', 'Cœur, sang et respiration',
            p("Le cœur est une pompe double. Le côté droit envoie le sang aux poumons pour qu'il "
              "se charge en oxygène ; le côté gauche le renvoie dans tout le corps."),
            ul("Les **artères** partent du cœur, les **veines** y reviennent",
               "Les **capillaires** sont si fins que les échanges se font à travers leur paroi",
               "Les **globules rouges** transportent l'oxygène grâce à l'hémoglobine",
               "Les **globules blancs** défendent l'organisme"),
            p("Dans les poumons, l'air atteint les **alvéoles**, minuscules sacs dont la surface "
              "totale dépasse celle d'un terrain de badminton. C'est cette surface énorme, "
              "repliée dans la cage thoracique, qui rend les échanges gazeux assez rapides pour "
              "soutenir un effort."),
        ),

        chapter('immunite', 'Immunité et vaccination',
            p("Face à un microbe, le corps réagit en deux temps. L'immunité **innée** intervient "
              "immédiatement et sans distinction. L'immunité **adaptative** met quelques jours, "
              "vise précisément l'intrus — et **garde la mémoire**."),
            p("C'est cette mémoire que la vaccination utilise. Un vaccin présente à l'organisme "
              "une forme inoffensive de l'agent : le corps apprend à le reconnaître sans subir "
              "la maladie. Lors d'une vraie rencontre, la réponse est immédiate."),
            ul("Les **antibiotiques** agissent sur les bactéries, jamais sur les virus — un antibiotique contre une grippe ne sert à rien",
               "Un traitement interrompu trop tôt sélectionne les bactéries les plus résistantes : c'est ainsi que naît l'antibiorésistance",
               "Se laver les mains reste le geste le plus efficace contre la transmission, avant tout médicament"),
        ),

        chapter('hygiene', 'Eau, hygiène et maladies courantes',
            p("Beaucoup de maladies très répandues se transmettent par l'eau ou par les "
              "moustiques, et se préviennent par des gestes simples plutôt que par des soins "
              "coûteux."),
            ul("**Paludisme** : transmis par l'anophèle, qui pique surtout la nuit — la moustiquaire imprégnée est la protection la plus efficace",
               "**Diarrhées et choléra** : eau contaminée — faire bouillir ou traiter l'eau, se laver les mains avant de cuisiner",
               "**Bilharziose** : parasite des eaux douces stagnantes — éviter de se baigner dans les mares et canaux",
               "**Typhoïde** : aliments ou eau souillés — laver les fruits à l'eau propre"),
            p("Éliminer les eaux stagnantes autour de la maison — vieux pneus, bidons, soucoupes "
              "de pots — supprime les gîtes larvaires des moustiques. C'est une mesure gratuite "
              "et collective : elle ne fonctionne bien que si tout le quartier la pratique."),
        ),
    ),

    course(
        'ecologie-et-environnement',
        'Écologie et environnement',
        "Écosystèmes, cycles naturels et pression humaine — lus depuis l'Afrique de l'Ouest.",
        'Biologie', 'HIGH_SCHOOL',

        chapter('ecosystemes', 'Écosystèmes et chaînes alimentaires',
            p("Un écosystème rassemble des êtres vivants et leur milieu, reliés par des échanges "
              "de matière et d'énergie. L'énergie y circule dans un seul sens ; la matière, elle, "
              "tourne en boucle."),
            ul("Les **producteurs** (plantes) captent l'énergie solaire",
               "Les **consommateurs** mangent d'autres êtres vivants",
               "Les **décomposeurs** (bactéries, champignons) rendent la matière minérale au sol"),
            p("À chaque niveau d'une chaîne alimentaire, environ **90 % de l'énergie est perdue** "
              "en chaleur. C'est pourquoi les chaînes dépassent rarement quatre ou cinq maillons, "
              "et pourquoi il faut beaucoup plus de surface cultivée pour nourrir quelqu'un de "
              "viande que de céréales."),
        ),

        chapter('cycles', "Les grands cycles",
            p("L'eau, le carbone et l'azote circulent en permanence entre l'atmosphère, les sols "
              "et les êtres vivants. Ces cycles sont anciens et stables — mais pas insensibles."),
            p("Le **cycle du carbone** est celui que l'activité humaine perturbe le plus. Brûler "
              "charbon, pétrole et gaz libère en quelques décennies du carbone que la "
              "photosynthèse avait mis des millions d'années à enfouir. Le surplus s'accumule "
              "dans l'atmosphère et retient la chaleur."),
            ul("Le **cycle de l'eau** : évaporation, condensation, précipitations, ruissellement",
               "Le **cycle de l'azote** dépend de bactéries fixatrices, souvent logées dans les racines des légumineuses",
               "D'où une pratique agricole ancienne et efficace : alterner céréales et légumineuses pour restaurer le sol sans engrais"),
        ),

        chapter('pressions', 'Pressions et réponses',
            p("En Afrique de l'Ouest, quatre pressions dominent, et elles se renforcent "
              "mutuellement plutôt que de s'additionner simplement."),
            ul("**Déforestation** — bois de chauffe, agriculture, urbanisation : le sol nu s'érode et perd sa fertilité",
               "**Érosion côtière** — le littoral togolais recule de plusieurs mètres par an par endroits",
               "**Désertification** — au nord, la dégradation des sols réduit les surfaces cultivables",
               "**Déchets plastiques** — ils bouchent les caniveaux, ce qui aggrave les inondations en saison des pluies"),
            p("Les réponses existantes ne sont pas seulement technologiques : reboisement avec "
              "des essences locales, foyers améliorés qui divisent par deux la consommation de "
              "bois, agroforesterie, gestion communautaire des ordures. Leur efficacité tient "
              "moins au dispositif qu'à l'implication de ceux qui vivent sur place."),
            quote("Un problème environnemental est presque toujours aussi un problème "
                  "d'organisation collective. La technique seule ne suffit jamais."),
        ),
    ),
]
