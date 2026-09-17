# -*- coding: utf-8 -*-
"""Langues, Littérature, Médecine."""
from common import course, chapter, p, h, ul, quote, code, link

COURSES = [

    # ─────────────────────────── Langues ───────────────────────────

    course(
        'anglais-debutant',
        'Anglais : les bases',
        "Les structures de phrase, les temps essentiels et le vocabulaire du quotidien — "
        "de quoi tenir une conversation simple.",
        'Langues', 'MIDDLE_SCHOOL',

        chapter('structure', 'La phrase anglaise',
            p("L'anglais suit un ordre strict : **sujet – verbe – complément**. Là où le français "
              "tolère des déplacements, l'anglais les refuse souvent, et l'ordre porte à lui seul "
              "une partie du sens."),
            code("I     eat    rice.        Je mange du riz.\n"
                 "She   reads  a book.      Elle lit un livre.\n"
                 "They  play   football.    Ils jouent au football."),
            p("Trois différences qui reviennent constamment dans les copies :"),
            ul("L'adjectif se place **avant** le nom : *a red car*, jamais *a car red*",
               "Le sujet ne s'omet jamais : on dit *It is raining*, pas *Is raining*",
               "La négation et la question passent par l'auxiliaire **do** : *I do not know*, *Do you know?*"),
        ),

        chapter('temps', 'Les temps essentiels',
            p("Quatre temps couvrent l'essentiel de la conversation courante."),
            code("Present simple      I work every day.      (habitude)\n"
                 "Present continuous  I am working now.      (en cours)\n"
                 "Past simple         I worked yesterday.    (fini, daté)\n"
                 "Future (will/going) I will work tomorrow.  (à venir)"),
            p("Le **present simple** prend un `-s` à la troisième personne du singulier : "
              "*he works*, *she goes*, *it rains*. C'est la faute la plus fréquente chez les "
              "francophones, parce que le français n'a pas d'équivalent audible."),
            p("La distinction simple / continu n'existe pas en français et demande un peu "
              "d'habitude : *I eat rice* signifie « j'ai l'habitude de manger du riz », *I am "
              "eating rice* signifie « je suis en train d'en manger, maintenant »."),
        ),

        chapter('quotidien', 'Se présenter et demander',
            p("Quelques structures apprises par cœur permettent de démarrer une conversation et "
              "d'en sortir sans blocage."),
            ul("*My name is… / I'm from Lomé, Togo. / I'm a student.*",
               "*How are you? — I'm fine, thank you. And you?*",
               "*Could you repeat, please? / Could you speak more slowly?*",
               "*I don't understand. / How do you say … in English?*",
               "*Excuse me, where is…? / How much is it?*"),
            p("Retenez surtout les deux phrases de secours — *Could you repeat, please?* et "
              "*I don't understand* — car elles permettent de rester dans la conversation au "
              "lieu de l'interrompre. Progresser en langue tient beaucoup à cela : rester engagé "
              "malgré l'incompréhension."),
        ),
    ),

    course(
        'anglais-academique',
        'Anglais académique',
        "Lire un article scientifique, prendre des notes et écrire un résumé en anglais — "
        "les compétences qui ouvrent l'accès à la documentation.",
        'Langues', 'UNIVERSITY',

        chapter('lire', 'Lire efficacement',
            p("On ne lit pas un article scientifique du début à la fin. Sa structure — souvent "
              "**IMRaD** : Introduction, Methods, Results, and Discussion — permet une lecture "
              "sélective, et c'est ainsi que les chercheurs eux-mêmes procèdent."),
            ul("Lisez le **résumé** (*abstract*) pour décider si l'article vous concerne",
               "Puis l'**introduction** et la **conclusion**, qui posent la question et la réponse",
               "Les **méthodes** seulement si vous devez évaluer la fiabilité ou reproduire",
               "Les **résultats** en regardant d'abord figures et tableaux"),
            p("Ne cherchez pas chaque mot inconnu dans le dictionnaire : essayez d'abord le sens "
              "par le contexte, et ne vérifiez que les termes qui bloquent la compréhension "
              "générale. Le vocabulaire technique d'un domaine est en réalité assez restreint et "
              "se fixe vite par répétition."),
        ),

        chapter('vocabulaire', 'Le vocabulaire de la recherche',
            p("Certaines formulations reviennent dans tous les articles, quel que soit le domaine. "
              "Les reconnaître accélère considérablement la lecture."),
            ul("*This paper argues that…* — l'auteur annonce sa thèse",
               "*Previous studies have shown…* — état de l'art",
               "*However / Nevertheless* — attention, un renversement arrive",
               "*These findings suggest…* — une conclusion prudente, pas une certitude",
               "*Further research is needed* — les limites reconnues par l'auteur"),
            p("Notez la prudence systématique du ton : *suggest*, *may*, *appear to*. Ce n'est "
              "pas de la timidité, c'est une norme du discours scientifique — affirmer plus que "
              "ce que les données soutiennent est considéré comme une faute."),
            p("Faux amis fréquents : *actually* signifie « en fait » et non « actuellement » ; "
              "*eventually* signifie « finalement » et non « éventuellement » ; *to control* "
              "signifie « maîtriser » plus souvent que « vérifier »."),
        ),

        chapter('ecrire', 'Écrire un résumé',
            p("Un bon résumé en anglais est court, factuel et structuré. Quatre phrases suffisent "
              "souvent, une par fonction."),
            code("1. Context   : Malaria remains a leading cause of death in West Africa.\n"
                 "2. Question  : This study examines whether … improves …\n"
                 "3. Method    : Data were collected from 400 households in Lomé.\n"
                 "4. Result    : The results show a 25 % reduction in …"),
            ul("Préférez la **voix active** quand elle est naturelle : *We collected data* est plus clair que *Data were collected*",
               "Des phrases courtes : une idée par phrase",
               "Pas de mot dont vous ne maîtrisez pas l'usage — la clarté vaut mieux que l'effet",
               "Relisez en cherchant spécifiquement les `-s` de la troisième personne et les articles"),
        ),
    ),

    # ───────────────────────── Littérature ─────────────────────────

    course(
        'methodologie-de-la-dissertation',
        'Méthodologie : dissertation et commentaire',
        "Analyser un sujet, construire un plan et rédiger une copie qui tient debout — "
        "la méthode plutôt que la recette.",
        'Littérature', 'HIGH_SCHOOL',

        chapter('sujet', 'Analyser le sujet',
            p("La plus grande part des mauvaises notes vient du hors-sujet, pas du manque de "
              "connaissances. Consacrer un quart d'heure à l'analyse du sujet est le meilleur "
              "investissement possible."),
            ul("Repérez les **mots-clés** et définissez-les — un mot mal défini fait dévier toute la copie",
               "Identifiez le **verbe de consigne** : *analyser*, *discuter*, *commenter* n'appellent pas le même travail",
               "Cherchez la **tension** du sujet : ce qui fait qu'on peut en débattre",
               "Formulez la **problématique** sous forme de question précise"),
            quote("Un sujet sans tension n'est pas un sujet de dissertation. S'il n'y a rien à "
                  "discuter, c'est que vous l'avez mal lu."),
        ),

        chapter('plan', 'Construire un plan',
            p("Le plan est un raisonnement, pas un rangement thématique. Chaque partie doit faire "
              "**avancer** la réponse, de sorte que l'ordre des parties ne soit pas interchangeable."),
            ul("**Dialectique** : thèse / antithèse / synthèse — pour un sujet qui invite à discuter",
               "**Analytique** : constat / causes / conséquences — pour un sujet explicatif",
               "**Thématique** : plusieurs angles sur une même question — le plus risqué, car il glisse facilement vers le catalogue"),
            p("Un test simple : si vous pouvez intervertir deux parties sans que le texte perde "
              "son sens, votre plan est une liste, pas un raisonnement."),
            p("Chaque sous-partie suit le même trajet : une **idée** annoncée, un **exemple** "
              "précis, une **analyse** qui relie l'exemple à l'idée. L'exemple sans analyse ne "
              "prouve rien ; l'idée sans exemple n'est qu'une affirmation."),
        ),

        chapter('rediger', 'Rédiger',
            p("L'introduction se rédige en quatre temps — amorce, présentation du sujet, "
              "problématique, annonce du plan — et il vaut mieux l'écrire **après** avoir "
              "construit le plan, même si elle se lit en premier."),
            p("La conclusion répond à la problématique, puis ouvre sur une perspective plus large. "
              "Elle n'introduit aucun argument nouveau : ce qui arrive en conclusion arrive trop tard."),
            ul("Des transitions explicites entre les parties : le correcteur doit voir l'articulation",
               "Une idée par paragraphe, annoncée dès la première phrase",
               "Citations exactes et entre guillemets ; une citation approximative se remarque",
               "Gardez cinq minutes pour la relecture orthographique — c'est la correction la plus rentable"),
        ),

        chapter('commentaire', 'Le commentaire de texte',
            p("Le commentaire diffère de la dissertation : il part du texte et n'en sort pas. "
              "Il s'agit de montrer **comment** un texte produit son effet, pas de résumer ce "
              "qu'il raconte."),
            ul("Repérez le **genre**, la **situation d'énonciation**, le **registre**",
               "Relevez les procédés : figures de style, rythme, choix du lexique, temps verbaux",
               "Reliez systématiquement le procédé à son **effet** : « l'anaphore crée un martèlement qui… »",
               "Ne paraphrasez jamais : redire le texte en moins bien n'est pas l'analyser"),
        ),
    ),

    course(
        'litterature-africaine-francophone',
        'Littérature africaine francophone',
        "Des premiers textes de la négritude aux écritures contemporaines : les œuvres, "
        "les débats et ce qu'ils disent de leur époque.",
        'Littérature', 'HIGH_SCHOOL',

        chapter('oralite', "De l'oralité à l'écrit",
            p("Avant l'écrit colonial, la transmission littéraire passait par la parole : contes, "
              "épopées, proverbes, généalogies. Le **griot** n'était pas un amuseur mais un "
              "dépositaire — mémoire d'une lignée et d'une communauté."),
            p("L'épopée de Soundiata, qui raconte la fondation de l'empire du Mali au XIIIe "
              "siècle, a été transmise oralement pendant des siècles avant d'être fixée par "
              "écrit. Sa forme porte encore les marques de l'oralité : répétitions, formules, "
              "rythme fait pour être dit."),
            ul("La **répétition** n'est pas une maladresse : elle est une technique de mémorisation",
               "Le **proverbe** condense un raisonnement dans une image",
               "Le conte assume une fonction éducative explicite"),
            p("Cette matrice orale ne disparaît pas avec l'écrit : elle passe dans le roman. Les "
              "structures narratives, les interventions du conteur et le rythme de nombreux "
              "textes africains contemporains en viennent directement."),
        ),

        chapter('negritude', 'La négritude et ses débats',
            p("Dans les années 1930 à Paris, Aimé Césaire, Léopold Sédar Senghor et Léon-Gontran "
              "Damas formulent la **négritude** : revendication d'une identité et d'une dignité "
              "noires contre l'assimilation coloniale."),
            p("Le mouvement fut immédiatement discuté, y compris — et surtout — par des auteurs "
              "africains. Le reproche principal : en affirmant une essence noire, il reprenait "
              "la catégorie même que le colonisateur avait forgée. Wole Soyinka l'a résumé d'une "
              "formule restée célèbre, selon laquelle le tigre ne proclame pas sa « tigritude »."),
            ul("*Cahier d'un retour au pays natal* (1939), Aimé Césaire",
               "*Chants d'ombre* (1945), Léopold Sédar Senghor",
               "*Pigments* (1937), Léon-Gontran Damas"),
            p("Ce débat n'est pas clos, et c'est ce qui le rend intéressant à étudier : il pose "
              "une question toujours actuelle sur ce qu'une identité revendiquée doit à ce "
              "contre quoi elle se construit."),
        ),

        chapter('romans', 'Le roman des indépendances',
            p("Les années 1950-1970 voient naître un roman critique, d'abord tourné contre la "
              "colonisation, puis — et c'est le tournant — contre les pouvoirs issus des "
              "indépendances eux-mêmes."),
            ul("*L'Enfant noir* (1953), Camara Laye — l'enfance guinéenne et la séparation d'avec le monde des pères",
               "*Une si longue lettre* (1979), Mariama Bâ — la condition des femmes, la polygamie, sous forme épistolaire",
               "*Les Soleils des indépendances* (1968), Ahmadou Kourouma — la désillusion politique, dans une langue française travaillée par le malinké",
               "*Le Devoir de violence* (1968), Yambo Ouologuem — une relecture violente et controversée de l'histoire précoloniale"),
            p("Kourouma mérite une attention particulière pour la **langue**. Il ne traduit pas "
              "le malinké en français : il fait subir au français la syntaxe et les images du "
              "malinké. La langue de l'ancien colonisateur devient un matériau qu'on reforme, "
              "ce qui est une réponse littéraire au débat de la négritude."),
        ),

        chapter('contemporain', 'Écritures contemporaines',
            p("La littérature africaine francophone actuelle est écrite depuis le continent et "
              "depuis les diasporas, et déplace ses sujets : migration, ville, mémoire, genre, "
              "rapport à la langue."),
            ul("Ken Bugul (Sénégal) — l'exil et le retour, l'écriture de soi",
               "Alain Mabanckou (Congo) — l'oralité, l'humour, le regard décalé",
               "Léonora Miano (Cameroun) — les identités afro-descendantes",
               "Fatou Diome (Sénégal) — la migration et ses illusions",
               "Sami Tchak (Togo) — le désir, la marge, le déplacement"),
            p("Une question traverse ces œuvres : pour qui écrit-on, et dans quelle langue ? "
              "Publier à Paris, écrire en français, être lu d'abord en Europe — ces conditions "
              "matérielles pèsent sur les textes, et beaucoup d'auteurs contemporains en font "
              "ouvertement un sujet plutôt qu'un impensé."),
        ),
    ),

    # ─────────────────────────── Médecine ───────────────────────────

    course(
        'sante-publique-et-prevention',
        'Santé publique et prévention',
        "Raisonner à l'échelle d'une population : mesurer, prévenir, vacciner — et "
        "comprendre pourquoi la prévention est presque toujours plus efficace que le soin.",
        'Médecine', 'UNIVERSITY',

        chapter('mesurer', 'Mesurer la santé d\'une population',
            p("La santé publique ne raisonne pas sur des cas mais sur des taux. Deux indicateurs "
              "qu'on confond souvent portent des informations différentes."),
            ul("La **prévalence** : proportion de personnes atteintes à un instant donné",
               "L'**incidence** : nombre de nouveaux cas sur une période",
               "Le **taux de mortalité** : décès rapportés à la population",
               "La **létalité** : décès rapportés aux **malades** — pas à la population"),
            p("Une maladie chronique bien traitée voit sa prévalence augmenter alors que la "
              "situation s'améliore : les malades vivent plus longtemps. Lire une prévalence en "
              "hausse comme une aggravation est une erreur d'interprétation classique."),
            quote("Une corrélation n'est pas une causalité. Deux variables peuvent évoluer "
                  "ensemble parce qu'une troisième les influence toutes les deux."),
        ),

        chapter('prevention', 'Les trois niveaux de prévention',
            p("La prévention intervient à trois moments, et son coût comme son efficacité "
              "diminuent à mesure qu'on avance dans la maladie."),
            ul("**Primaire** : empêcher l'apparition — vaccination, eau potable, moustiquaires, éducation",
               "**Secondaire** : dépister tôt, quand le traitement est encore simple",
               "**Tertiaire** : limiter les complications et les séquelles chez le malade"),
            p("L'histoire la plus parlante est celle de John Snow à Londres en 1854 : en "
              "cartographiant les cas de choléra, il identifie une pompe à eau comme source de "
              "l'épidémie et la fait fermer. Il ignorait tout du vibrion cholérique — la "
              "bactérie ne serait identifiée que trente ans plus tard. L'épidémiologie a permis "
              "d'agir efficacement **avant** de comprendre le mécanisme."),
        ),

        chapter('vaccination', 'Vaccination et immunité collective',
            p("Un vaccin protège la personne vaccinée, et au-delà d'un certain seuil de "
              "couverture il protège aussi les autres : la chaîne de transmission se rompt faute "
              "de personnes réceptives. C'est l'**immunité collective**."),
            code("Seuil approximatif = 1 - 1/R₀\n\n"
                 "Rougeole, R₀ ≈ 15  ->  seuil ≈ 93 %\n"
                 "Grippe,   R₀ ≈ 2   ->  seuil ≈ 50 %"),
            p("Le seuil dépend donc de la contagiosité. C'est pourquoi la rougeole exige une "
              "couverture très élevée et réapparaît dès qu'elle fléchit un peu — elle est l'une "
              "des maladies les plus contagieuses connues."),
            p("Ce mécanisme protège ceux qui **ne peuvent pas** être vaccinés : nourrissons trop "
              "jeunes, personnes immunodéprimées. La vaccination est à la fois une décision "
              "individuelle et une contribution collective, et c'est ce qui rend le débat "
              "public difficile."),
        ),

        chapter('systemes', 'Systèmes de santé et accès aux soins',
            p("Un système de santé se juge sur trois dimensions à la fois : la **couverture** "
              "(qui est atteint), la **qualité** (les soins sont-ils efficaces) et la "
              "**protection financière** (se soigner ruine-t-il ?)."),
            ul("Les **soins de santé primaires** — centres de proximité, agents communautaires — traitent l'essentiel à faible coût",
               "Les **dépenses catastrophiques** de santé font basculer des ménages dans la pauvreté",
               "La **pénurie de personnel** est le premier facteur limitant dans de nombreux pays",
               "La disponibilité des **médicaments essentiels** compte plus que la technologie de pointe"),
            p("La déclaration d'Alma-Ata (1978) a posé les soins de santé primaires comme axe "
              "central des politiques de santé. Son constat reste vérifié : un centre de santé "
              "qui fonctionne, avec du personnel formé et des médicaments disponibles, sauve "
              "plus de vies par franc dépensé qu'un équipement hospitalier coûteux."),
        ),
    ),

    course(
        'premiers-secours',
        'Premiers secours',
        "Les gestes qui comptent dans les premières minutes : protéger, alerter, secourir. "
        "Un cours écrit ne remplace pas une formation pratique.",
        'Médecine', 'HIGH_SCHOOL',

        chapter('principes', 'Protéger, alerter, secourir',
            p("Trois gestes dans cet ordre, toujours. L'inversion est la cause la plus fréquente "
              "de sur-accident."),
            ul("**Protéger** : sécuriser les lieux avant d'approcher — un secouriste blessé devient une victime de plus",
               "**Alerter** : appeler les secours en donnant lieu précis, nature de l'accident, nombre de victimes, état apparent",
               "**Secourir** : agir dans la limite de ce que l'on sait faire"),
            p("Au Togo : **117** pour la police, **118** pour les pompiers, **8200** pour le SAMU. "
              "Ne raccrochez pas le premier — l'opérateur guide et pose des questions utiles."),
            quote("Ce cours est une introduction. Les gestes de réanimation s'apprennent en "
                  "présentiel, sur mannequin, auprès de la Croix-Rouge ou de la protection "
                  "civile. Lire ne suffit pas à savoir faire."),
        ),

        chapter('inconscience', 'Victime inconsciente',
            p("Deux questions dans l'ordre : la personne **répond-elle** ? **respire-t-elle** ? "
              "La réponse détermine tout le reste."),
            ul("Parlez fort, secouez doucement l'épaule : pas de réaction, la victime est inconsciente",
               "Libérez les voies aériennes : basculez doucement la tête en arrière, menton relevé",
               "Regardez, écoutez, sentez pendant dix secondes"),
            p("**Elle respire** : placez-la en position latérale de sécurité, sur le côté, bouche "
              "ouverte vers le sol. Cela empêche la langue d'obstruer et les vomissements "
              "d'être inhalés. Surveillez la respiration en attendant les secours."),
            p("**Elle ne respire pas** : alertez immédiatement et commencez les compressions "
              "thoraciques — au centre de la poitrine, environ cent compressions par minute, en "
              "laissant la poitrine remonter entre chaque. Continuez jusqu'à l'arrivée des "
              "secours ou la reprise d'une respiration normale."),
        ),

        chapter('urgences', 'Situations courantes',
            p("Quelques situations fréquentes, et le geste juste pour chacune."),
            ul("**Hémorragie** : compression directe sur la plaie avec un tissu propre, sans relâcher, et allonger la victime",
               "**Étouffement** : cinq claques dans le dos, puis compressions abdominales si l'obstruction persiste",
               "**Brûlure** : arroser à l'eau tempérée pendant au moins quinze minutes, retirer bagues et vêtements non collés",
               "**Fracture suspectée** : immobiliser sans tenter de remettre en place, ne pas déplacer sauf danger immédiat",
               "**Convulsions** : écarter les objets dangereux, protéger la tête, **ne rien mettre dans la bouche**"),
            p("Trois erreurs répandues et dangereuses : mettre de la glace directement sur une "
              "brûlure, faire boire une personne inconsciente, et déplacer un blessé du dos ou "
              "de la nuque hors d'un danger immédiat."),
        ),
    ),
]
