package net.skyworld.suite;

import java.util.*;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Read-only command presentation, bundled in each plugin without a new runtime dependency. */
public final class SuiteCommandUi {
    private SuiteCommandUi() {}
    public static final String SOURCE_URL = "https://github.com/moerail/Skyworld-Railway/tree/suite-2026.12.02";
    private static final List<String> LANGUAGES = List.of("zh", "en", "fr", "ja", "jp", "ru");
    private static final int PAGE_SIZE = 8;
    record Entry(String root, String syntax, String zh, String en, String fr, String ja, String ru) {
        String description(String language) {
            return switch (language) { case "en" -> en; case "fr" -> fr; case "ja" -> ja; case "ru" -> ru; default -> zh; };
        }
    }
    private static final List<Entry> ENTRIES = List.of(
        new Entry("st", "drive", "声明并获得当前列车驾驶权", "Claim driving control of the current train", "Prendre la commande du train actuel", "現在の列車の操作権を取得", "Получить управление текущим поездом"),
        new Entry("st", "release", "释放驾驶权并施加紧急制动", "Release driving control and command EB", "Rendre la commande et demander le freinage d'urgence", "操作権を解放し非常ブレーキを指令", "Освободить управление и включить EB"),
        new Entry("st", "cab", "打开驾驶台", "Open the driving desk", "Ouvrir le pupitre de conduite", "運転台を開く", "Открыть кабину"),
        new Entry("st", "hotbar", "切换快捷栏驾驶手柄", "Toggle hotbar driving controls", "Activer ou désactiver la conduite par barre rapide", "ホットバー運転操作を切替", "Переключить управление хотбаром"),
        new Entry("st", "forward|neutral|backward", "设置换向器", "Set the reverser", "Régler l'inverseur", "逆転器を設定", "Установить реверсор"),
        new Entry("st", "p1|p2|p3|p4|n|b1|b2|b3|b4|b5|b6|b7|eb", "力行、惰行、常用或紧急制动", "Power, coast, service or emergency brake", "Traction, marche sur l'erre, freinage de service ou d'urgence", "力行・惰行・常用／非常ブレーキ", "Тяга, выбег, служебный или экстренный тормоз"),
        new Entry("st", "horn|bell", "鸣笛或车钟", "Sound the horn or bell", "Actionner l'avertisseur ou la cloche", "警笛・ベル", "Подать гудок или звонок"),
        new Entry("st", "lang zh|en|fr|jp|ru", "设置游戏内语言（ja 也支持）", "Set in-game language (ja also accepted)", "Choisir la langue en jeu (ja également accepté)", "ゲーム内言語を設定（ja も可）", "Выбрать язык игры (ja также поддерживается)"),
        new Entry("st", "speedunit kph|mph|block/tick", "设置速度显示单位", "Set the displayed speed unit", "Choisir l'unité de vitesse", "速度表示単位を設定", "Выбрать единицу отображения скорости"),
        new Entry("st", "list", "列出编组；管理员在空列表时获得一分钟重置验证码", "List trains; administrators receive a one-minute reset code when empty", "Lister les trains ; code de réinitialisation d'une minute si la liste est vide pour les administrateurs", "編成一覧。空の場合、管理者に１分間有効なリセットコードを表示", "Список поездов; при пустом списке администратор получает код сброса на минуту"),
        new Entry("st", "info [train]", "查询列车状态", "Inspect train status", "Consulter l'état du train", "列車状態を確認", "Просмотреть состояние поезда"),
        new Entry("st", "scan [radius]", "扫描附近矿车", "Scan nearby minecarts", "Rechercher les wagonnets proches", "周辺のトロッコを検索", "Найти ближайшие вагонетки"),
        new Entry("st", "connect [radius]", "连接附近矿车", "Couple nearby minecarts", "Atteler les wagonnets proches", "周辺のトロッコを連結", "Сцепить ближайшие вагонетки"),
        new Entry("st", "create <name> [radius]", "创建编组", "Create a consist", "Créer une rame", "編成を作成", "Создать состав"),
        new Entry("st", "append <train> [radius]", "追加附近车辆", "Append nearby vehicles", "Ajouter les véhicules proches", "周辺車両を追加", "Добавить ближайшие вагонетки"),
        new Entry("st", "unlink", "解除最近一辆矿车的编组绑定", "Remove the nearest minecart from its consist", "Retirer le wagonnet le plus proche de sa rame", "最寄りのトロッコを編成から解除", "Исключить ближайшую вагонетку из состава"),
        new Entry("st", "remove <train>", "移除列车", "Remove a train", "Supprimer un train", "列車を削除", "Удалить поезд"),
        new Entry("st", "start <train> [speed]", "启用旧目标速度控制", "Start legacy target-speed control", "Activer l'ancien contrôle de vitesse cible", "旧目標速度制御を開始", "Запустить прежний регулятор целевой скорости"),
        new Entry("st", "stop <train>", "停车", "Stop a train", "Arrêter le train", "停車", "Остановить поезд"),
        new Entry("st", "reverse <train>", "请求换向", "Request reversal", "Demander l'inversion", "方向転換を要求", "Запросить смену направления"),
        new Entry("st", "speed <train> <speed>", "设置旧目标速度", "Set legacy target speed", "Régler l'ancienne vitesse cible", "旧目標速度を設定", "Задать прежнюю целевую скорость"),
        new Entry("st", "maxspeed <train> <speed>", "设置列车速度上限", "Set train speed limit", "Régler la vitesse maximale du train", "列車最高速度を設定", "Задать предел скорости поезда"),
        new Entry("st", "spacing <train> <spacing>", "设置车间距", "Set vehicle spacing", "Régler l'espacement des véhicules", "車両間隔を設定", "Задать интервал вагонеток"),
        new Entry("st", "property <train> <key> [value]", "查询或设置属性，无需 set", "Read or set a property; no set keyword needed", "Lire ou modifier une propriété, sans mot-clé set", "属性を確認・設定（set 不要）", "Прочитать или задать свойство; слово set не требуется"),
        new Entry("st", "property <train> trainnumber [number|clear]", "查询、设置或清除车次号", "Read, set or clear the train running number", "Lire, définir ou effacer le numéro de circulation", "列車番号の確認・設定・消去", "Прочитать, задать или очистить номер рейса"),
        new Entry("st", "tag <train> add|remove|list [tag]", "管理标签", "Manage tags", "Gérer les étiquettes", "タグを管理", "Управлять тегами"),
        new Entry("st", "owner <train> add|remove|list [player]", "管理所有者", "Manage owners", "Gérer les propriétaires", "所有者を管理", "Управлять владельцами"),
        new Entry("st", "route <train> set|add|clear|list [destination...]", "管理目的地列表", "Manage destination lists", "Gérer les destinations", "行先リストを管理", "Управлять списком назначений"),
        new Entry("st", "savedtrain list", "列出编组模板", "List consist templates", "Lister les modèles de rame", "編成テンプレート一覧", "Список шаблонов составов"),
        new Entry("st", "savedtrain save <train> <template>", "保存编组模板", "Save a consist template", "Enregistrer un modèle de rame", "編成テンプレートを保存", "Сохранить шаблон состава"),
        new Entry("st", "savedtrain spawn <template> [train]", "生成模板列车", "Spawn a template train", "Créer un train depuis un modèle", "テンプレートから列車を生成", "Создать поезд по шаблону"),
        new Entry("st", "switch list|scan|info|set|remove|cleanup", "管理道岔；set 使用 straight 或 diverging", "Manage switches; set takes straight or diverging", "Gérer les aiguilles ; set accepte straight ou diverging", "分岐器管理。set は straight または diverging", "Управлять стрелками; set принимает straight или diverging"),
        new Entry("st", "balise|origin|end [info|list]", "查询线路设备", "Inspect line equipment", "Consulter les équipements de ligne", "線路設備を確認", "Проверить оборудование линии"),
        new Entry("st", "mileage [train]", "查看线路与里程", "Show line and mileage", "Afficher la ligne et le point kilométrique", "路線・キロ程を表示", "Показать линию и путевую координату"),
        new Entry("st", "clearkm <line>", "清除线路里程标定", "Clear line mileage calibration", "Effacer le repérage kilométrique de la ligne", "路線キロ程の標定を消去", "Очистить калибровку координат линии"),
        new Entry("st", "admin release|p1..p4|b1..b7|n|eb <train>", "管理员强制控车", "Administrator train control", "Commande administrateur du train", "管理者による列車制御", "Управление поездом администратором"),
        new Entry("st", "syncstatus", "查询运动同步诊断", "Inspect motion synchronization", "Diagnostiquer la synchronisation du mouvement", "移動同期の診断", "Диагностика синхронизации движения"),
        new Entry("st", "save|reload", "保存或重载配置", "Save or reload configuration", "Enregistrer ou recharger la configuration", "設定を保存・再読込", "Сохранить или перезагрузить настройки"),
        new Entry("stcs", "inspect", "检查附近的 STCS 标记", "Inspect the nearest STCS marker", "Examiner le repère STCS le plus proche", "最寄りの STCS 標識を確認", "Проверить ближайший маркер STCS"),
        new Entry("stcs", "status", "查询轨道图状态", "Show RailGraph status", "Afficher l'état du graphe", "軌道図の状態を表示", "Показать состояние RailGraph"),
        new Entry("stcs", "ma fs|release", "司机申请 FS／释放 MA；demand 为 fs 别名", "Request FS/release MA; demand is an alias for fs", "Demander FS/libérer la MA ; demand est un alias de fs", "FS の要求／MA の解放。demand は fs の別名", "Запросить FS/освободить MA; demand — псевдоним fs"),
        new Entry("stcs", "ma status", "管理员只读查询 MA 和阻塞原因", "Read-only MA/blocker diagnostics for administrators", "Diagnostic MA et blocages en lecture seule (administrateur)", "管理者用 MA・阻害要因の参照専用診断", "Диагностика MA/блокировок для администратора, только чтение"),
        new Entry("stcs", "competition [cancel <UUID>]", "管理员查看竞争组；全部停稳撤回许可后可取消，保留占用", "Inspect competition groups; cancel only after all stop/release, retaining occupancy", "Inspecter les conflits ; annuler après arrêt et retrait des MA, occupations conservées", "競合グループ確認。全停止・MA撤回後のみ取消、占有保持", "Группы конфликтов; отмена после остановки и отзыва MA, занятость сохраняется"),
        new Entry("stcs", "automatic [train|UUID]", "只读：自动路径、正式EoA、下一道岔、锁与相关车身阻挡", "Read-only automatic path, formal EoA, next point, locks and body blockers", "Lecture seule : itinéraire, EoA, prochain aiguillage, verrous et occupations", "参照専用：自動経路・EoA・次の転轍器・ロック・占有", "Только чтение: автопуть, EoA, стрелка, замки и занятость"),
        new Entry("stcs", "ma reset-ledger <code> confirm", "管理员：空 /st list 的一分钟验证码加现场巡查后重建影子账本；需重启", "Administrator: use the one-minute empty /st list code after track inspection to reset the shadow ledger; restart required", "Administrateur : code valable une minute obtenu avec /st list vide, inspection des voies, puis réinitialisation du registre d'occupation ; redémarrage requis", "管理者：空の /st list で得た１分間有効なコードと現地確認でシャドー台帳を再作成。再起動が必要", "Администратор: после осмотра пути используйте минутный код пустого /st list для сброса теневого реестра; нужен перезапуск"),
        new Entry("stcs", "admin status", "查询 ATP 模式", "Show ATP mode", "Afficher le mode ATP", "ATP モードを確認", "Показать режим ATP"),
        new Entry("stcs", "admin ma restart", "恢复因写入故障停用的 MA 服务；保留占用，需重新申请", "Recover MA after an I/O failure; retain occupancy, demand again", "Rétablir le service MA après une erreur E/S ; occupation conservée, nouvelle demande requise", "入出力障害後の MA サービス復旧。占有維持・再要求が必要", "Восстановить MA после ошибки ввода-вывода; занятость сохраняется, нужен новый запрос"),
        new Entry("stcs", "admin isolate true|false", "切除／接通列控通道，保留只读里程", "Isolate/reconnect train control; retain read-only mileage", "Isoler/rétablir la commande ; conserver le kilométrage en lecture seule", "列控制御を開放／接続。キロ程の参照は維持", "Изолировать/подключить управление; путевая координата доступна для чтения"),
        new Entry("stcs", "admin bypass true|false", "切换监督旁路", "Toggle supervision bypass", "Activer/désactiver le contournement de supervision", "監視バイパスを切替", "Переключить обход контроля"),
        new Entry("stcs", "admin shadow true|false", "切换无防护影子测试；受状态转换限制", "Toggle unprotected shadow testing; transition guards apply", "Basculer les essais sans protection ; transitions contrôlées", "無防護シャドーテストを切替。状態遷移条件あり", "Переключить теневые испытания без защиты с проверкой переходов"),
        new Entry("stcs", "admin active true|false", "切换强制保护；false进入RECOVERING；enforce为兼容别名", "Toggle ACTIVE protection; false enters RECOVERING; enforce is a legacy alias", "Activer la protection ACTIVE ; false passe en RECOVERING ; enforce reste un alias", "強制保護を切替。falseでRECOVERINGへ。enforceは互換別名", "Переключить защиту ACTIVE; false переводит в RECOVERING; enforce — совместимый псевдоним"),
        new Entry("stcs", "occupancy [train-name|uuid]", "查询保留占用，不代表轨道空闲", "Inspect retained occupancy; not proof of track clearance", "Consulter l'occupation conservée ; ne prouve pas la libération", "保持された在線情報を確認。非在線の証明ではありません", "Проверить сохранённую занятость; это не доказательство свободности пути"),
        new Entry("stcs", "rebuild", "重扫登记设备，保留未加载区域的既有连接", "Rescan registered equipment, retaining unloaded topology", "Rescanner les équipements en conservant la topologie non chargée", "登録設備を再走査。未読込区間の既存接続を保持", "Повторно сканировать зарегистрированное оборудование с сохранением незагруженной топологии"),
        new Entry("stcs", "export", "导出当前轨道图", "Export the current RailGraph", "Exporter le graphe actuel", "現在の軌道図を出力", "Экспортировать текущий RailGraph"),
        new Entry("stcs", "switch info|change", "查询或转换附近道岔", "Inspect or change the nearest switch", "Examiner ou manœuvrer l'aiguille proche", "最寄り分岐器を確認・転換", "Проверить или перевести ближайшую стрелку"),
        new Entry("sta", "", "共享报文契约与服务注册，无行车控制命令", "Shared message contracts and service registry; no driving commands", "Contrats de messages et registre de services ; aucune commande de conduite", "共有報文仕様・サービス登録。運転制御コマンドなし", "Общие контракты сообщений и реестр сервисов; команд вождения нет"),
        new Entry("skypcc", "", "网页调度显示；语言在网页右上角切换", "Web control-centre display; select language in the web header", "Affichage du poste de commande ; langue dans l'en-tête web", "指令所 Web 表示。言語は画面右上で切替", "Диспетчерский веб-экран; язык выбирается в заголовке страницы")
    );

    public static String language(Plugin plugin, CommandSender sender) {
        Plugin stf = plugin.getServer().getPluginManager().getPlugin("SkyTrainFolia");
        if (stf != null && stf.isEnabled()) try {
            return normalize(String.valueOf(stf.getClass().getMethod("commandUiLanguage", CommandSender.class).invoke(stf, sender)));
        } catch (ReflectiveOperationException | RuntimeException ignored) { }
        return sender instanceof Player p ? normalize(p.getLocale()) : "zh";
    }

    static String normalize(String language) {
        String base = Objects.requireNonNullElse(language, "zh").toLowerCase(Locale.ROOT).split("[-_]")[0];
        return base.equals("jp") ? "ja" : List.of("zh", "en", "fr", "ja", "ru").contains(base) ? base : "en";
    }

    private static String text(String lang, String zh, String en, String fr, String ja, String ru) {
        return switch (lang) { case "en" -> en; case "fr" -> fr; case "ja" -> ja; case "ru" -> ru; default -> zh; };
    }

    public static boolean handle(Plugin plugin, CommandSender sender, String root, String[] args) {
        String action = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        if (!action.equals("help") && !action.equals("version")) return false;
        String lang = language(plugin, sender);
        int page = 1;
        boolean valid = true;
        if (action.equals("version")) {
            valid = args.length <= 2 && (args.length < 2 || LANGUAGES.contains(args[1].toLowerCase(Locale.ROOT)));
            if (valid && args.length == 2) lang = normalize(args[1]);
        } else {
            try {
                if (args.length > 3) valid = false;
                if (args.length >= 2) {
                    if (LANGUAGES.contains(args[1].toLowerCase(Locale.ROOT))) {
                        lang = normalize(args[1]);
                        if (args.length > 2) valid = false;
                    } else page = Integer.parseInt(args[1]);
                }
                if (args.length == 3) {
                    if (!LANGUAGES.contains(args[2].toLowerCase(Locale.ROOT))) valid = false;
                    else lang = normalize(args[2]);
                }
            } catch (NumberFormatException ex) { valid = false; }
        }
        if (!valid || page < 1 || page > pageCount(root)) {
            send(sender, root, text(lang,"参数无效","Invalid arguments","Arguments invalides","引数が無効", "Неверные аргументы")
                + ": /" + root + " help [page] [zh|en|fr|ja|ru] | /" + root + " version [zh|en|fr|ja|ru]");
            return true;
        }
        if (action.equals("version")) {
            send(sender, root, text(lang,"已安装的套件版本","Installed suite versions","Versions installées","インストール済みバージョン", "Установленные версии комплекта"));
            for (String name : List.of("SkyTrainFolia", "STCS", "SkyworldTrainAPI", "SkyPCC", "SkyATO-Lite")) {
                Plugin installed = plugin.getServer().getPluginManager().getPlugin(name);
                send(sender, root, name + ": " + (installed == null
                    ? text(lang,"未安装","Not installed","Non installé","未導入", "Не установлен")
                    : installed.getDescription().getVersion() + " [" + (installed.isEnabled()
                        ? text(lang,"已启用","Enabled","Activé","有効", "Включён")
                        : text(lang,"未启用","Disabled","Désactivé","無効", "Отключён")) + "]"));
            }
            send(sender, root, protectionSummary(lang));
            send(sender, root, "Source / 源代码 (MIT / AGPL-3.0): " + SOURCE_URL);
        } else {
            for (String line : helpLines(root, lang, page)) send(sender, root, line);
        }
        return true;
    }

    static int pageCount(String root) {
        long count = ENTRIES.stream().filter(e -> e.root.equals(root)).count();
        return Math.max(1, (int)((count + PAGE_SIZE - 1) / PAGE_SIZE));
    }

    static List<String> helpLines(String root, String lang, int page) {
        List<String> lines = new ArrayList<>();
        lines.add("/" + root + " " + text(lang,"帮助","Help","Aide","ヘルプ", "Справка") + " " + page + "/" + pageCount(root));
        lines.add("/" + root + " version [zh|en|fr|ja|ru] - " + text(lang,"查询实际安装版本","Show installed versions","Afficher les versions installées","導入バージョンを表示", "Показать установленные версии"));
        ENTRIES.stream().filter(e -> e.root.equals(root)).skip((long)(page-1)*PAGE_SIZE).limit(PAGE_SIZE)
            .forEach(e -> lines.add((e.syntax.isEmpty() ? "" : "/" + root + " " + e.syntax + " - ") + e.description(lang)));
        lines.add("/" + root + " help [page] [zh|en|fr|ja|ru] - " + text(lang,"切页／临时选择语言；默认跟随 /st lang",
            "Page/language override; defaults to /st lang","Page/langue temporaire ; suit /st lang par défaut","ページ／一時言語指定。既定は /st lang", "Страница/временный язык; по умолчанию следует /st lang")
            + " | Source / 源代码 (MIT / AGPL-3.0): " + SOURCE_URL);
        return List.copyOf(lines);
    }

    public static List<String> complete(String root, String[] args) {
        if (args.length < 2) return List.of();
        String action=args[0].toLowerCase(Locale.ROOT);
        List<String> options=new ArrayList<>();
        if (action.equals("version") && args.length==2) options.addAll(LANGUAGES);
        if (action.equals("help") && args.length==2) {
            for(int p=1;p<=pageCount(root);p++) options.add(String.valueOf(p));
            options.addAll(LANGUAGES);
        }
        if (action.equals("help") && args.length==3) options.addAll(LANGUAGES);
        String prefix=args[args.length-1].toLowerCase(Locale.ROOT);
        return options.stream().filter(s->s.startsWith(prefix)).toList();
    }

    private static void send(CommandSender sender, String root, String line) {
        String prefix = switch (root) { case "st" -> "§7[SkyTrain] §f"; case "stcs" -> "§e[STCS] §f"; default -> ""; };
        sender.sendMessage(prefix + line);
    }

    static String protectionSummary(String lang) {
        return "STA: v1–v11; " + text(lang,
            "默认请求 FS，启用可执行 ATP；行车仍需有效 MA。影子模式仅用于显式测试。",
            "FS requested by default; executable ATP enabled. A valid MA is required to move. Shadow mode is explicit testing only.",
            "FS demandé par défaut, ATP exécutoire actif ; une MA valide reste nécessaire. Le mode fantôme est réservé aux essais explicites.",
            "既定でFSを要求、実行型ATPを有効化。走行には有効なMAが必要です。影方式は明示的な試験用です。",
            "По умолчанию запрашивается FS, действует ATP; для движения нужна действующая MA. Теневой режим — только для явных испытаний.");
    }
}
