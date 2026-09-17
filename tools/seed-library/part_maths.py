# -*- coding: utf-8 -*-
"""Mathématiques."""
from common import course, chapter, p, h, ul, quote, code, link

COURSES = [

    course(
        'algebre-de-base',
        'Algèbre de base',
        "Variables, équations linéaires et mise en équation de problèmes concrets : "
        "passer d'un énoncé en français à une équation qu'on sait résoudre.",
        'Mathématiques', 'HIGH_SCHOOL',

        chapter('intro', "Pourquoi l'algèbre",
            p("L'algèbre remplace des nombres inconnus par des symboles, ce qui permet de "
              "décrire une situation **avant** de connaître toutes ses valeurs. C'est l'outil "
              "qui transforme un énoncé en équation."),
            p("Un exemple : un taxi-moto demande 500 F de prise en charge plus 150 F par "
              "kilomètre. Vous ne savez pas encore combien de kilomètres vous ferez. En "
              "appelant `k` ce nombre, le prix s'écrit `500 + 150k` — une seule expression "
              "qui décrit tous les trajets possibles d'un coup."),
            ul("Une **variable** est un nom donné à une valeur qu'on cherche",
               "Une **équation** affirme que deux expressions sont égales",
               "**Résoudre**, c'est trouver les valeurs qui rendent l'égalité vraie"),
        ),

        chapter('equations', 'Équations linéaires',
            p("Une équation linéaire relie une variable à des constantes par des additions "
              "et des multiplications. On la résout en appliquant la même opération des "
              "deux côtés jusqu'à isoler la variable."),
            p("Reprenons le taxi-moto. Vous avez 2 000 F en poche : jusqu'où pouvez-vous "
              "aller ? Il faut résoudre `500 + 150k = 2000`."),
            code("500 + 150k = 2000\n"
                 "      150k = 2000 - 500      (on retire 500 des deux côtés)\n"
                 "      150k = 1500\n"
                 "         k = 1500 / 150      (on divise des deux côtés par 150)\n"
                 "         k = 10"),
            p("Dix kilomètres. La règle unique derrière tout le calcul : *ce qu'on fait "
              "d'un côté, on le fait de l'autre*. L'égalité est une balance, et elle reste "
              "en équilibre tant qu'on traite les deux plateaux pareil."),
            ul("Vérifiez toujours en réinjectant : 500 + 150 × 10 = 2 000 ✓",
               "Une solution qui ne vérifie pas l'équation de départ signale une erreur de signe, "
               "presque à coup sûr"),
        ),

        chapter('mise-en-equation', "Mettre un problème en équation",
            p("C'est l'étape que les élèves ratent le plus souvent, et ce n'est pas du calcul : "
              "c'est de la lecture. La méthode tient en quatre gestes."),
            ul("**Nommer** l'inconnue, avec son unité : « soit `n` le nombre de sacs »",
               "**Traduire** chaque phrase de l'énoncé en expression algébrique",
               "**Écrire** l'égalité que l'énoncé affirme",
               "**Résoudre**, puis relire l'énoncé pour vérifier que la réponse a du sens"),
            p("Exemple. Une revendeuse achète des sacs de riz à 18 000 F l'unité et les revend "
              "21 500 F. Ses frais de transport sont de 25 000 F pour le lot entier. Combien de "
              "sacs doit-elle vendre pour rentrer dans ses frais ?"),
            code("Bénéfice par sac : 21500 - 18000 = 3500 F\n"
                 "Bénéfice total   : 3500n - 25000\n"
                 "Rentrer dans ses frais : 3500n - 25000 = 0\n"
                 "                              n = 25000 / 3500 ≈ 7,14"),
            p("On ne vend pas 0,14 sac : il en faut **8**. C'est le genre de détail que seule "
              "la relecture de l'énoncé rattrape — la mathématique donne 7,14, la situation "
              "impose d'arrondir vers le haut."),
        ),

        chapter('inequations', 'Inéquations et intervalles',
            p("Une inéquation dit « au moins », « au plus », « pas plus de ». Elle se résout "
              "comme une équation, avec **une** exception qui coûte des points à chaque "
              "examen : multiplier ou diviser par un nombre négatif inverse le sens du signe."),
            code("-3x > 12\n"
                 "   x < -4        (÷ par -3 : le > devient <)"),
            p("La raison est visible sur une droite graduée : multiplier par un négatif "
              "retourne l'axe. Ce qui était à droite passe à gauche."),
            ul("`x ≥ 5` se lit « x vaut 5 ou plus » et se note `[5 ; +∞[`",
               "Le crochet tourné vers l'intérieur inclut la borne, vers l'extérieur l'exclut",
               "L'infini n'est jamais inclus — on n'atteint pas l'infini"),
        ),
    ),

    course(
        'fractions-et-proportions',
        'Fractions, pourcentages et proportions',
        "Une seule idée sous trois habits : comparer deux quantités. De quoi lire un prix, "
        "une remise ou une recette sans se tromper.",
        'Mathématiques', 'MIDDLE_SCHOOL',

        chapter('fractions', "Ce qu'est vraiment une fraction",
            p("Une fraction n'est pas deux nombres empilés : c'est **une division qu'on n'a pas "
              "encore faite**. `3/4` est le résultat de 3 partagé en 4, soit 0,75."),
            p("Cette façon de la voir règle la plupart des blocages. Pourquoi `3/4` est-il plus "
              "grand que `2/3` ? Parce que 0,75 > 0,666… Il suffit de faire la division quand "
              "l'intuition manque."),
            ul("Le **numérateur** (en haut) compte les parts qu'on prend",
               "Le **dénominateur** (en bas) dit en combien de parts on a coupé",
               "Plus le dénominateur est grand, plus chaque part est petite"),
            p("Additionner exige un dénominateur commun, pour une raison très concrète : on ne "
              "peut pas additionner des quarts et des tiers, pas plus que des litres et des "
              "kilos. Il faut d'abord les exprimer dans la même unité."),
            code("1/4 + 1/3 = 3/12 + 4/12 = 7/12"),
        ),

        chapter('pourcentages', 'Pourcentages',
            p("Un pourcentage est une fraction dont le dénominateur est 100, et rien d'autre. "
              "`15 %` c'est `15/100`, c'est-à-dire 0,15. Tout le reste en découle."),
            ul("Prendre 15 % d'une somme : **multiplier par 0,15**",
               "Augmenter de 15 % : multiplier par **1,15**",
               "Diminuer de 15 % : multiplier par **0,85**"),
            p("Le piège classique : une hausse de 20 % suivie d'une baisse de 20 % ne ramène "
              "**pas** au prix de départ. 10 000 × 1,20 = 12 000, puis 12 000 × 0,80 = 9 600. "
              "On a perdu 400 F. La raison : les deux pourcentages ne portent pas sur la même base."),
            quote("Un pourcentage sans la base sur laquelle il porte ne veut rien dire. "
                  "« 30 % d'augmentation » — de quoi ?"),
        ),

        chapter('proportionnalite', 'Proportionnalité',
            p("Deux grandeurs sont proportionnelles quand le rapport entre elles reste constant. "
              "Si 3 mètres de tissu coûtent 4 500 F, alors 1 mètre coûte 1 500 F, et ce nombre "
              "— le **coefficient de proportionnalité** — répond à toutes les questions suivantes."),
            code("3 m  -> 4 500 F\n"
                 "1 m  -> 1 500 F     (on divise par 3)\n"
                 "7 m  -> 10 500 F    (on multiplie par 7)"),
            p("C'est ce qu'on appelle le passage par l'unité, et c'est plus sûr que le produit "
              "en croix appris par cœur : on sait à chaque ligne *ce qu'on est en train de calculer*."),
            p("Attention : tout n'est pas proportionnel. Le prix d'un taxi avec prise en charge "
              "ne l'est pas — doubler la distance ne double pas le prix, parce qu'il y a un "
              "montant fixe au départ. Un tableau de proportionnalité doit passer par zéro."),
        ),

        chapter('echelles', 'Échelles et conversions',
            p("Une échelle est une proportion entre un plan et le terrain. `1/25 000` signifie "
              "qu'un centimètre sur la carte vaut 25 000 centimètres sur le sol, soit 250 mètres."),
            ul("Convertir des cm en m : diviser par 100",
               "Des m en km : diviser par 1 000",
               "Faire la conversion **avant** de répondre, jamais après — c'est là que les erreurs se glissent"),
            p("Exercice : sur une carte au 1/50 000, deux villages sont distants de 6 cm. "
              "Quelle distance réelle ? 6 × 50 000 = 300 000 cm = 3 000 m = **3 km**."),
        ),
    ),

    course(
        'geometrie-du-plan',
        'Géométrie du plan',
        "Angles, triangles, Thalès et Pythagore : les outils qui permettent de mesurer "
        "ce qu'on ne peut pas atteindre.",
        'Mathématiques', 'MIDDLE_SCHOOL',

        chapter('angles', 'Angles et droites',
            p("La géométrie sert à établir des certitudes à partir de très peu d'informations. "
              "Deux droites parallèles coupées par une sécante suffisent à connaître huit angles "
              "en n'en mesurant qu'un seul."),
            ul("Les angles **opposés par le sommet** sont égaux",
               "Les angles **correspondants** formés par deux parallèles sont égaux",
               "Les angles **alternes-internes** sont égaux",
               "Deux angles **supplémentaires** font 180°, deux angles **complémentaires** font 90°"),
            p("La somme des angles d'un triangle vaut toujours 180°. Ce n'est pas une convention : "
              "ça se démontre en traçant, par un sommet, la parallèle au côté opposé — les angles "
              "alternes-internes reconstituent l'angle plat."),
        ),

        chapter('pythagore', 'Le théorème de Pythagore',
            p("Dans un triangle **rectangle**, le carré de l'hypoténuse égale la somme des carrés "
              "des deux autres côtés. L'hypoténuse est toujours le côté opposé à l'angle droit, "
              "et c'est toujours le plus long."),
            code("a² + b² = c²      (c = hypoténuse)\n\n"
                 "Exemple : a = 3, b = 4\n"
                 "9 + 16 = 25  ->  c = 5"),
            p("Son usage le plus utile est la **réciproque** : si les trois longueurs vérifient "
              "l'égalité, alors le triangle est rectangle. C'est ainsi qu'un maçon vérifie qu'un "
              "mur part bien à angle droit, avec une corde marquée à 3, 4 et 5 unités — la règle "
              "dite « du 3-4-5 », qui ne demande aucun instrument."),
        ),

        chapter('thales', 'Le théorème de Thalès',
            p("Thalès dit que des parallèles découpent deux droites sécantes en segments "
              "proportionnels. Concrètement : il permet de mesurer une hauteur inaccessible "
              "à partir d'une ombre."),
            p("Un bâton d'un mètre planté droit projette une ombre de 40 cm. Au même instant, "
              "un cocotier projette une ombre de 6 m. Les rayons du soleil étant parallèles, les "
              "deux triangles sont semblables :"),
            code("hauteur du bâton   1 m        hauteur du cocotier\n"
                 "---------------- = ------  =  -------------------\n"
                 "ombre du bâton     0,40 m           6 m\n\n"
                 "hauteur = 6 × (1 / 0,40) = 15 m"),
            p("On vient de mesurer un arbre de quinze mètres avec un bâton et un mètre ruban. "
              "C'est exactement ce pour quoi la géométrie a été inventée."),
        ),

        chapter('aires', 'Périmètres, aires et volumes',
            p("Une confusion coûte cher aux examens : le périmètre est une **longueur** (en m), "
              "l'aire une **surface** (en m²), le volume un **espace** (en m³). Les unités sont "
              "le meilleur garde-fou — si votre résultat est en m² alors qu'on demandait une "
              "longueur, la formule est fausse."),
            ul("Rectangle : périmètre `2(L + l)`, aire `L × l`",
               "Triangle : aire `(base × hauteur) / 2`",
               "Cercle : périmètre `2πr`, aire `πr²`",
               "Pavé droit : volume `L × l × h`",
               "Cylindre : volume `πr²h`"),
            p("Un réflexe utile : doubler toutes les longueurs d'une figure multiplie son aire "
              "par 4 et son volume par 8. C'est pourquoi un sac deux fois plus haut, large et "
              "profond contient huit fois plus, pas deux fois."),
        ),
    ),

    course(
        'statistiques-et-probabilites',
        'Statistiques et probabilités',
        "Lire un tableau de données sans se faire avoir, et calculer une probabilité "
        "sans confondre chance et certitude.",
        'Mathématiques', 'HIGH_SCHOOL',

        chapter('moyenne', 'Moyenne, médiane, étendue',
            p("Trois indicateurs répondent à trois questions différentes, et les confondre "
              "conduit à des conclusions fausses."),
            ul("La **moyenne** : le total partagé également entre tous",
               "La **médiane** : la valeur qui coupe l'effectif en deux moitiés",
               "L'**étendue** : l'écart entre la plus grande et la plus petite valeur"),
            p("Pourquoi les deux premières diffèrent-elles ? Prenons les revenus mensuels de "
              "cinq personnes : 40 000, 45 000, 50 000, 55 000 et 2 000 000 F. La moyenne vaut "
              "438 000 F — un chiffre que **personne** ne gagne. La médiane vaut 50 000 F, et "
              "décrit bien mieux le groupe."),
            quote("La moyenne est sensible aux valeurs extrêmes, la médiane ne l'est pas. "
                  "Quand une distribution est déséquilibrée, la médiane est plus honnête."),
        ),

        chapter('representations', 'Représenter des données',
            p("Un graphique est un argument, pas une simple illustration. Les mêmes chiffres "
              "peuvent convaincre du contraire selon la façon dont on les dessine."),
            ul("Un axe vertical qui ne part pas de zéro **exagère** les écarts",
               "Un diagramme circulaire n'a de sens que si les parts forment un tout",
               "Des barres de largeurs inégales trompent l'œil, qui compare des surfaces"),
            p("Quand vous lisez un graphique dans un journal, regardez d'abord l'axe et l'échelle, "
              "avant la courbe. C'est la première compétence statistique utile dans la vie courante."),
        ),

        chapter('probabilites', 'Probabilités',
            p("Une probabilité est un nombre entre 0 et 1 : 0 signifie impossible, 1 signifie "
              "certain. Pour des issues **équiprobables**, elle se calcule comme le nombre de "
              "cas favorables divisé par le nombre de cas possibles."),
            code("Un dé à 6 faces, probabilité d'obtenir un nombre pair :\n"
                 "cas favorables = {2, 4, 6} -> 3\n"
                 "cas possibles  = 6\n"
                 "P = 3/6 = 0,5"),
            p("L'erreur la plus répandue s'appelle l'illusion du joueur : croire qu'après cinq "
              "« pile » d'affilée, « face » devient plus probable. La pièce n'a pas de mémoire. "
              "La probabilité reste 0,5 au sixième lancer, exactement comme au premier."),
            ul("Deux événements sont **incompatibles** s'ils ne peuvent pas se produire ensemble : `P(A ou B) = P(A) + P(B)`",
               "Ils sont **indépendants** si l'un n'influence pas l'autre : `P(A et B) = P(A) × P(B)`",
               "La probabilité de l'événement contraire : `P(non A) = 1 - P(A)` — souvent le chemin le plus court"),
        ),
    ),

    course(
        'fonctions-et-derivees',
        'Fonctions et dérivées',
        "Ce qu'une fonction décrit, ce que sa dérivée mesure, et pourquoi la dérivée "
        "répond aux questions de maximum et de vitesse.",
        'Mathématiques', 'HIGH_SCHOOL',

        chapter('fonctions', "La notion de fonction",
            p("Une fonction est une machine : on lui donne un nombre, elle en rend un autre, "
              "et elle rend **toujours le même** pour une entrée donnée. C'est cette unicité "
              "qui distingue une fonction d'une relation quelconque."),
            code("f(x) = 2x + 3\n"
                 "f(0) = 3      f(1) = 5      f(4) = 11"),
            ul("L'**ensemble de définition** liste les entrées autorisées",
               "L'**image** d'un nombre est ce que la fonction lui associe",
               "Un **antécédent** de y est un x tel que f(x) = y — il peut y en avoir plusieurs, ou aucun"),
            p("Sur un graphique, la règle d'unicité se lit directement : toute droite verticale "
              "coupe la courbe d'une fonction en un point au plus."),
        ),

        chapter('affines', 'Fonctions affines et second degré',
            p("Une fonction **affine** `f(x) = ax + b` a pour représentation une droite. Le "
              "coefficient `a` est la pente : il dit de combien y monte quand x augmente de 1. "
              "Le nombre `b` est l'ordonnée à l'origine, la valeur en zéro."),
            p("C'est la fonction du tarif de taxi vu en algèbre : `b` est la prise en charge, "
              "`a` le prix du kilomètre."),
            p("Une fonction du **second degré** `f(x) = ax² + bx + c` dessine une parabole. Son "
              "signe dépend du discriminant `Δ = b² - 4ac` :"),
            ul("`Δ > 0` : deux racines, la parabole coupe l'axe des abscisses en deux points",
               "`Δ = 0` : une racine double, elle le touche sans le traverser",
               "`Δ < 0` : aucune racine réelle, elle reste entièrement d'un côté"),
        ),

        chapter('derivees', 'La dérivée',
            p("La dérivée mesure la **vitesse de variation** d'une fonction. Si `f(t)` donne la "
              "position d'un véhicule à l'instant `t`, alors `f'(t)` donne sa vitesse à cet "
              "instant précis — pas sa vitesse moyenne, sa vitesse instantanée."),
            p("Géométriquement, `f'(x)` est la pente de la tangente à la courbe au point "
              "d'abscisse x. Une pente positive signale une fonction croissante, une pente "
              "négative une fonction décroissante."),
            code("(x^n)'   = n·x^(n-1)\n"
                 "(kx)'    = k\n"
                 "(k)'     = 0\n"
                 "(u + v)' = u' + v'\n"
                 "(uv)'    = u'v + uv'"),
            p("D'où l'usage le plus courant : là où une fonction atteint un maximum ou un "
              "minimum, sa tangente est horizontale, donc **sa dérivée s'annule**. Chercher le "
              "bénéfice maximal d'une entreprise, c'est résoudre `f'(x) = 0` puis vérifier le "
              "signe de la dérivée de part et d'autre."),
        ),
    ),
]
