(() => {
  'use strict';
  const languages = ['zh', 'en', 'fr', 'ja'];
  const rows = [
["No intent reported for this train","运营快照中没有这列车的意图","Aucune intention pour ce train","この列車の意図が未報告です"],
["No usable plan geometry","当前没有可展示的路径几何","Aucune géométrie de trajet exploitable","表示できる経路形状がありません"],
["Train observation stale","列车观测缺失或已过期","Observation du train périmée","列車観測は欠落または期限切れです"],
["Intent graph version differs","意图与当前轨道图版本不一致","Version du graphe différente","意図と現在の線路図の版が一致しません"],
["Tracking or snapshot time unavailable","定位或快照时间未确认","Position ou horodatage non confirmé","位置または観測時刻が未確認です"],
["Last reported task: {phase}; {reason}","最近报告的任务：{phase}；{reason}","Dernière mission : {phase} ; {reason}","直近の報告：{phase}・{reason}"],
["Automatic driving intent","自动驾驶意图","Intention de conduite automatique","自動運転の意図"],
["Plan only; movement requires valid MA","仅为计划；运行仍须有效MA","Plan uniquement ; MA valide requise","計画のみ・走行には有効なMAが必要"],
["Intent unavailable or stale","意图不可用或已过期","Intention indisponible ou périmée","意図は利用不可または期限切れ"],
["Leg {current}/{total}; {count} reversals remaining","第 {current}/{total} 段；还需折返 {count} 次","Étape {current}/{total} ; {count} rebroussements restants","第 {current}/{total} 区間・残り {count} 回折返し"],
["Whole-tail point clearance: {distance} blocks","整列车尾道岔净空：{distance} 格","Dégagement derrière le train : {distance} blocs","列車後端の転轍器離隔：{distance} ブロック"],
["Leg {number}","第 {number} 段","Étape {number}","第 {number} 区間"],
["Reverse at {position}","在 {position} 折返","Rebrousser à {position}","{position} で折返し"],
["Stop at {position}","开往 {position} 停车","Arrêt à {position}","{position} に停車"],
["Traffic competition","进路竞争解消","Résolution des conflits","進路競合の解消"],
["STCS arbitration; MA still required","由STCS逐车放行，行车仍需有效MA","Arbitrage STCS ; MA valide toujours requise","STCSによる順次通行・有効なMAが必要"],
["Competition data unavailable; no clearance implied","竞争组数据不可用，不能据此判断可通行","Données indisponibles ; aucune autorisation implicite","競合データ利用不可・通行可能を意味しません"],
["No competition groups","当前无竞争组","Aucun groupe de conflit","競合グループなし"],
["Cleared {done}/{total}; stopped {seconds}/{required}s","已出清 {done}/{total}；停稳确认 {seconds}/{required}秒","Dégagés {done}/{total} ; arrêt {seconds}/{required}s","解放済 {done}/{total}・停止確認 {seconds}/{required}秒"],
["Next batch","下一批等待","Lot suivant","次のグループ待ち"],
["Confirming batch standstill","确认整组停车","Confirmation de l’arrêt","全列車の停止確認"],
["Withdrawing old permissions","撤回旧许可","Retrait des autorisations","旧許可の撤回"],
["Sequential admission","逐车放行","Passage séquentiel","順次通行"],
["Held for inspection","保持／需人工核查","Bloqué ; vérification requise","保留・手動点検が必要"],
["Batch resolved","本批解消完成","Lot résolu","グループ解消済"],
["Confirming stop","停车确认","Arrêt à confirmer","停止確認"],
["Waiting for MA withdrawal","等待撤回MA","Retrait MA attendu","MA撤回待ち"],
["Waiting in this batch","本批排队","En attente dans le lot","グループ内で待機"],
["Admitted; MA still required","已获区域准入，仍须MA","Admission à la zone ; MA requise","区域進入順を取得・MAが必要"],
["Batch restriction lifted","已解除本组限制","Restriction du lot levée","本グループの制限解除済"],
["Stop and await verification","保持停车／等待核查","Maintien à l’arrêt","停止保持・確認待ち"],
["Waiting for continuous standstill of the batch","等待整组连续停稳","Attente de l’arrêt continu de tout le lot","全列車の連続停止待ち"],
["GRAPH_CHANGED: stop, inspect and cancel this batch","GRAPH_CHANGED：需管理员停车核查后取消本组","GRAPH_CHANGED : arrêter, vérifier puis annuler le groupe","GRAPH_CHANGED：停止点検後に管理者がグループ解除"],
["Waiting for fresh complete observations, original control and protection","等待新鲜完整观测、原控制权与保护状态","Attente des observations complètes récentes et du contrôle valide","最新の完全な観測・運転権・保護状態の確認待ち"],
["BODY_IN_ZONE: physical vehicles cannot be cleared by cancelling reservations","BODY_IN_ZONE：车身已进入竞争区域，不能仅靠撤销预约解消","BODY_IN_ZONE : véhicule dans la zone ; retirer les réservations ne suffit pas","BODY_IN_ZONE：車体が区域内にあり予約撤回のみでは解消不可"],
["Waiting for confirmed old-MA release by the batch and late arrivals","等待本批与迟到列车撤回旧MA并确认","Attente du retrait confirmé des MA du lot et des arrivants","本グループと後着列車の旧MA撤回確認待ち"],
["Sequential admission in first-stop order","按最早停车顺序逐车放行","Passage selon l’ordre d’arrêt","先に停止した列車から順次通行"],
["Previous train and reservations clear; checking the next train","前车整列及预约出清，检查下一辆","Train précédent et réservations dégagés ; contrôle du suivant","先行列車と予約が解放済・次の列車を確認"],
["Batch clear; late arrivals may compete again","本批全部出清，解除迟到列车准入限制","Lot entièrement dégagé ; libération des arrivants","本グループ全列車が解放済・後着列車の制限を解除"],
["Waiting for late arrivals to stop and release conflicting reservations","等待迟到列车停稳并撤回冲突预约","Attente de l’arrêt des arrivants et du retrait des réservations","後着列車の停止と競合予約の撤回待ち"],
["Head waiting: exit, complete route, occupancy or reservations unconfirmed","队首等待：出口空间／完整通路／其他列车占用或预约未确认","Tête en attente : sortie, itinéraire ou occupations non confirmés","先頭待機：出口空間・通路・他列車の占有や予約が未確認"],
["Head admitted to the zone; a fresh formal MA is still required","队首已获区域准入，仍须重新申请正式MA","Tête admise dans la zone ; nouvelle MA toujours requise","先頭列車が区域進入順を取得・新たな正式MAが必要"],
["Cancelled after administrator inspection; body occupancy retained","管理员核查后取消；车身占用保留","Annulé après vérification ; occupations conservées","管理者確認後に取消・車体占有を保持"],
["Dispatch queue and decisions","派车队列与结果","File et décisions d’affectation","配車待ちと結果"],
["Preferred depot groups","偏好停车组（可不选）","Groupes de garage préférés (facultatif)","優先留置グループ（省略可）"],
["Vehicle supply","车辆来源范围","Périmètre des véhicules","車両供給範囲"],
["Global shared fleet","全局共享车池","Parc partagé global","全体共有車両"],
["Selected groups only","仅选中停车组","Groupes sélectionnés uniquement","選択グループのみ"],
["Preference tolerance seconds","偏好容忍代价（秒）","Tolérance de préférence (secondes)","優先許容コスト（秒）"],
["Maximum pickup estimate seconds","预计接客时间上限（秒）","Estimation maximale avant prise en charge (s)","迎車予測時間上限（秒）"],
["Awake entry reference","awake始发访问引用（可复制）","Référence de départ awake (copiable)","awake始発訪問参照（コピー可）"],
["Pickup {eta}s, cost {cost}s","预计接客 {eta} 秒，评分 {cost} 秒","Prise en charge estimée : {eta}s, coût : {cost}s","迎車予測 {eta} 秒、コスト {cost} 秒"],
['STORAGE_TOPOLOGY_UNCERTAIN','股道拓扑故障或未确认','Topologie de garage incertaine','留置線トポロジー未確認'],
["Centre berth: max {length} blocks · {access}","中心停车 · 最大车长 {length} 格 · {access}","Arrêt centré · longueur max. {length} blocs · {access}","中央停止・最大長 {length} ブロック・{access}"],
["Planned centre offset: {offset} blocks","计划中心偏移 {offset} 格","Décalage prévu du centre : {offset} blocs","予定中心オフセット {offset} ブロック"],
["SINGLE_ENDED","单端","Accès à une extrémité","片端出入"],
["DOUBLE_ENDED","双端","Accès aux deux extrémités","両端出入"],
["STORAGE_BOUNDARY_UNKNOWN","库位边界未确认","Limites de garage inconnues","留置境界未確認"],
["STORAGE_NO_EXIT","没有出入口","Aucun accès","出入口なし"],
["STORAGE_REVERSE_EDGE_UNKNOWN","缺少双向轨道图连接","Connexion inverse inconnue","逆方向接続未確認"],
["STORAGE_DUPLICATE_POSITION","库位停车点重叠","Positions de garage superposées","留置位置重複"],
["STORAGE_LOOP_OR_LIMIT","库位股道成环或搜索超限","Boucle ou limite de recherche","環状または探索上限"],
["STORAGE_LOOP","库位股道成环","Voie de garage en boucle","留置線が環状"],
["STORAGE_LOCATION_UNKNOWN","库位定位不确定","Position de garage inconnue","留置位置不明"],
['Balise','应答器','Balise','地上子'],['End','END 终点','END · fin','END 終点'],['Origin','ORIGIN 原点','ORIGIN · origine','ORIGIN 起点'],['Switch','道岔','Aiguillage','分岐器'],
["Selection highlight","选中高亮","Surbrillance de sélection","選択ハイライト"],
["Decrease highlight size","缩小高亮","Réduire la surbrillance","ハイライトを縮小"],
["Increase highlight size","放大高亮","Agrandir la surbrillance","ハイライトを拡大"],
["Reset highlight size","重置高亮大小","Réinitialiser la surbrillance","ハイライトの大きさをリセット"],
["Highlight colour","高亮颜色","Couleur de surbrillance","ハイライトの色"],
  ['Map layer','地图图层','Couche de carte','地図レイヤー'],
  ['Infrastructure map','工务地图','Carte des infrastructures','設備地図'],
  ['Operating routes','运营线路','Lignes d’exploitation','運行路線'],
  ['Operating route','运营线路','Ligne d’exploitation','運行路線'],
  ['All operating routes','全部运营线路','Toutes les lignes d’exploitation','すべての運行路線'],
  ['Depot','车辆段','Dépôt','車両基地'],
  ['All depots','全部车辆段','Tous les dépôts','すべての車両基地'],
  ['World','世界','Monde','ワールド'],
  ['Total berths','总列位','Places totales','総留置位置数'],
  ['Parked trains','目前停放列车','Trains garés','現在留置中の列車'],
  ['Operating trains','目前运行中列车','Trains en exploitation','運用中の列車'],
  ['Other / unknown trains','其他／状态未知列车','Autres trains / état inconnu','その他・状態不明の列車'],
  ['Operating trains have an active SAL task, including station stops and recovery holds.','运行中指持有SAL任务的列车，包含站停、暂停和故障恢复。','Les trains en exploitation ont une tâche SAL, y compris les arrêts et les maintiens de reprise.','運用中には、停車・一時停止・復旧待ちのSALタスクも含みます。'],
  ['Operating routes and depot berths','运营线路与车辆段停车点','Lignes d’exploitation et places de dépôt','運行路線と車両基地の留置位置'],
  ['Route draft','规划中','En préparation','計画中'],
  ['Route validated','已验证','Validée','検証済み'],
  ['Route published','已发布','Publiée','公開済み'],
  ['Depot berth','车辆段停车点','Place de dépôt','車両基地留置位置'],
  ['Operating data unavailable','运营数据不可用或已过期','Données d’exploitation indisponibles ou périmées','運行データを取得できないか期限切れです'],
  ['{n} operating routes','{n} 条运营线路','{n} lignes d’exploitation','運行路線 {n} 本'],
  ['None','无','Aucun','なし'],
  ['Unknown','未知','Inconnu','不明'],
  ['Berth unavailable','停车点不可用','Place indisponible','留置位置は使用不可'],
  ['Reserved for return','已预留回库','Réservée pour le retour','入庫用に予約済み'],
  ['Estimated draft connection','规划示意连接，尚未确认轨道路径','Liaison indicative, parcours non confirmé','計画上の接続・軌道経路未確認'],
  ['No operating map data','暂无运营地图数据','Aucune donnée de carte d’exploitation','運行地図データがありません'],
  ['Cirno','琪露诺','Cirno','チルノ'],
  ['Movement authority (MA)','行车许可（MA）','Autorisation de mouvement (MA)','移動許可（MA）'],
  ['{mode} MA: {n} m','{mode} 行车许可：{n} m','MA {mode} : {n} m','{mode} 移動許可：{n} m'],
  ['ALLOCATED','行车许可已分配','Autorisation attribuée','移動許可割当済み'],
  ['MA reservation','MA 预约','Réservation MA','MA 予約'],
  ['MA reservations','MA 预约','Réservations MA','MA 予約'],
  ['ATP · executable MA','ATP · 可执行行车许可','ATP · MA exécutable','ATP · 実行可能な移動許可'],
  ['Observation · no executable MA','观测视图 · 当前无可执行 MA','Observation · aucune MA exécutable','観測表示 · 実行可能な MA なし'],
  ['MA EoA: {n} m remaining','MA 终点：剩余 {n} m','Fin de MA : {n} m restants','MA 終端：残り {n} m'],
  ['Automatic train left its service route. Brakes held; approve SR segments to guide it home.','自动列车偏离运营线路，已保持制动；请逐段批准 SR 引导回库。','Train automatique hors itinéraire ; freinage maintenu. Approuvez les segments SR pour le retour.','自動列車が運行経路を逸脱。制動保持中。SR を区間ごとに承認して入庫してください。'],
  ['For automatic recovery, this approval also authorizes stopped Trip acknowledgement. TIMS must be complete; each further segment needs approval.','自动列车恢复时，本次批准也授权停稳后的 TR 确认；TIMS 必须完整，后续每一段仍须单独批准。','En récupération automatique, cette approbation autorise aussi l’acquittement TR à l’arrêt. TIMS complet requis ; chaque segment suivant exige une approbation.','自動復旧では、この承認に停車後の TR 確認も含まれます。TIMS の完全性が必要で、次の区間も個別承認が必要です。'],
  ['Station area','车站区域','Zone de gare','駅構内区域'],
  ['Hide station areas','隐藏车站区域','Masquer les zones de gare','駅構内区域を非表示'],
  ['Area unavailable','站区不可用或图版本已变化','Zone indisponible ou graphe modifié','区域利用不可・軌道図変更'],
  ['Selected line does not cross this area','所选线路不经过此站区','La ligne sélectionnée ne traverse pas cette zone','選択路線はこの区域を通りません'],
  ['Boundary','站界','Limite','駅境界'],
  ['Boundaries','站界','Limites','駅境界'],
  ['Tracks','股道','Voies','番線'],
  ['DRAFT','草案','Brouillon','下書き'],
  ['READY_TO_CONFIRM','待管理员确认','À confirmer','管理者確認待ち'],
  ['CONFIRMED','已确认','Confirmée','確認済み'],
  ['NEEDS_REVIEW','待复核','À réexaminer','再確認が必要'],
  ['INVALID','校验未通过','Validation échouée','検証不合格'],
  ['IN','优先接车','Entrée privilégiée','入線優先'],
  ['OUT','优先发车','Sortie privilégiée','出線優先'],
  ['NEUTRAL','双向中性','Bidirectionnelle','双方向'],
  ['NEED_TWO_BOUNDARIES','至少需要两块站界牌','Deux limites minimum','境界標が二つ以上必要'],
  ['BOUNDARY_NOT_ON_GRAPH','站界未匹配到轨道图','Limite absente du graphe','境界が軌道図にありません'],
  ['BOUNDARY_GEOMETRY_AMBIGUOUS','站界处轨道几何不明确','Géométrie de limite ambiguë','境界の線路形状が不明'],
  ['BOUNDARY_DIRECTION_AMBIGUOUS','站内方向不明确','Direction intérieure ambiguë','構内方向が不明'],
  ['DUPLICATE_BOUNDARY_POSITION','站界位置重复','Limites au même emplacement','境界位置が重複'],
  ['INSIDE_NOT_CONNECTED','站界的站内侧不连通','Côtés intérieurs non reliés','境界の構内側が未接続'],
  ['BOUNDARY_BYPASSED','存在绕过站界的通路','Passage contournant une limite','境界を迂回する経路があります'],
  ['GRAPH_UNKNOWN','轨道图有未知连接','Connexion du graphe inconnue','軌道図に不明な接続があります'],
  ['UNVERIFIED_END','轨道末端未核定','Extrémité non vérifiée','線路終端が未確認'],
  ['DUPLICATE_TRACK_NAME','股道名重复','Nom de voie dupliqué','番線名が重複'],
  ['TRACK_INVALID','股道校验未通过','Voie non valide','番線検証不合格'],
  ['TRACK_OVERLAP','股道区间重叠','Chevauchement de voies','番線区間が重複'],
  ['AREA_OVERLAP','站区轨道范围重叠','Chevauchement de zones','区域の線路範囲が重複'],
  ['Train integrity','列车完整性','Intégrité du train','列車完全性'],
  ['Integrity complete','完整','Intégrité confirmée','完全性確認済み'],
  ['Integrity unknown','完整性未知','Intégrité inconnue','完全性不明'],
  ['Integrity lost','失完整','Intégrité perdue','完全性喪失'],
  ['Revoke MA → TR','撤销 MA → TR','Révoquer MA → TR','MA 取消 → TR'],
  ['Moving or stopped, the selected train will enter TR and brake.','所选列车无论运行或停车，都会进入 TR 并制动。','En marche ou à l’arrêt, le train sélectionné passe en TR et freine.','選択列車は走行中も停車中も TR に移行し制動します。'],
  ['MA revoke unconfirmed. Check train state.','MA 撤销未确认，请核实列车状态。','Révocation MA non confirmée. Vérifiez le train.','MA 取消未確認。列車状態を確認してください。'],
  ['Pending SR','待批准 SR','SR en attente','承認待ち SR'],
  ['Enforced','强制保护','Protection active','保護有効'],
  ['{driver} requested {mode} MA. Result: {state} ({reason}); executable: {executable}.',
    '{driver} 申请 {mode} MA。结果：{state}（{reason}）；可执行：{executable}。',
    '{driver} a demandé une MA {mode}. Résultat : {state} ({reason}) ; exécutable : {executable}.',
    '{driver} が {mode} MA を要求。結果：{state}（{reason}）；実行可能：{executable}。'],
  ['{driver} released forward MA reservation. Train occupancy retained.',
    '{driver} 释放车前 MA 预约。车身占用保留。',
    '{driver} a libéré la réservation MA en avant. Occupation du train conservée.',
    '{driver} が前方 MA 予約を解放。車両在線は保持。'],
  ['{operator} approved SR for {train} to {node}.',
    '{operator} 批准 {train} 的 SR 至 {node}。',
    '{operator} a autorisé le SR de {train} jusqu’à {node}.',
    '{operator} が {train} の SR を {node} まで承認。'],
  ['Executable MA unavailable for {train} ({reason}). Stop at the last confirmed EoA.',
    '{train} 的可执行 MA 已不可用（{reason}）。须在最后确认的 EoA 前停车。',
    'MA exécutable indisponible pour {train} ({reason}). Arrêt à la dernière EoA confirmée.',
    '{train} の実行可能 MA が失効（{reason}）。最終確認済み EoA までに停止。'],
  ['Approve SR to this point','批准 SR 至此处','Autoriser le SR jusqu’ici','この地点まで SR を許可'],
  ['SR approval','SR 审批','Autorisation SR','SR 承認'],
  ['Approve SR','批准 SR','Autoriser le SR','SR を承認'],
  ['SR approved','SR 已批准','SR autorisé','SR 承認済み'],
  ['Adjacent distance','相邻设备距离','Distance à l’équipement adjacent','隣接設備までの距離'],
  ['Change switch','转换道岔','Manœuvrer l’aiguille','転てつ器を転換'],
  ['Expand log','向上展开日志','Agrandir le journal','ログを拡大'],
  ['Restore log','恢复日志高度','Réduire le journal','ログの高さを戻す'],
  ['Type','类型','Type','種類'],
  ['Coordinates','坐标','Coordonnées','座標'],
  ['Graph revision','轨道图版本','Révision du graphe','軌道図リビジョン'],
  ['Graph snapshot','轨道图快照','Instantané du graphe','軌道図スナップショット'],
  ['Ports','道岔端口','Branches','分岐ポート'],
  ['Transitions','允许通路','Passages autorisés','許可経路'],
  ['Endpoints','端点','Extrémités','端点'],
  ['Length','长度','Longueur','長さ'],
  ['Intervals','占用／预约区间','Intervalles d’occupation / réservation','在線・予約区間'],
  ['Infrastructure','线路设备','Infrastructure','線路設備'],
  ["{operator} changed ATP mode: {from} → {to}.", "{operator} 切换 ATP 模式：{from} → {to}。", "{operator} a changé le mode ATP : {from} → {to}.", "{operator} が ATP モードを変更：{from} → {to}。"],
  ["{driver} requested shadow MA. Result at request: {state} ({reason}). No ATP intervention.", "{driver} 申请影子 MA。申请时结果：{state}（{reason}）。ATP 不动作。", "{driver} a demandé une MA d'observation. Résultat à la demande : {state} ({reason}). ATP inactif.", "{driver} がシャドー MA を要求。要求時の結果：{state}（{reason}）。ATP 非介入。"],
  ["{driver} released forward shadow reservations. Train occupancy retained; no brake command.", "{driver} 已释放车前影子预约。车身占用保留，不触发制动。", "{driver} a libéré les réservations d'observation en avant. Occupation conservée ; aucun ordre de freinage.", "{driver} が前方のシャドー予約を解放。在線情報を保持。ブレーキ指令なし。"],
  [
    "Poste de commande centralisée",
    "行车调度中心",
    "Poste de commande centralisée",
    "運行指令所"
  ],
  [
    "Network",
    "路网",
    "Réseau",
    "路線網"
  ],
  [
    "Fit",
    "全图",
    "Cadrer",
    "全体表示"
  ],
  [
    "Line",
    "线路",
    "Ligne",
    "路線"
  ],
  [
    "All lines",
    "全部线路",
    "Toutes les lignes",
    "全路線"
  ],
  [
    "Rolling stock",
    "车辆",
    "Matériel roulant",
    "車両"
  ],
  [
    "Graph",
    "轨道图",
    "Graphe",
    "軌道図"
  ],
  [
    "Trains",
    "列车",
    "Trains",
    "列車"
  ],
  [
    "Inspector",
    "详细信息",
    "Détails",
    "詳細"
  ],
  [
    "Train",
    "列车",
    "Train",
    "列車"
  ],
  [
    "Status",
    "状态",
    "État",
    "状態"
  ],
  [
    "Mode",
    "驾驶模式",
    "Mode de conduite",
    "運転モード"
  ],
  [
    "ATP mode",
    "ATP 模式",
    "Mode ATP",
    "ATP モード"
  ],
  [
    "Shadow MA",
    "影子行车许可（MA）",
    "MA en mode observation",
    "シャドー MA"
  ],
  [
    "EoA",
    "行车许可终点（EoA）",
    "Fin d'autorisation (EoA)",
    "移動許可終端（EoA）"
  ],
  [
    "MA reason",
    "MA 分配原因",
    "Motif de la MA",
    "MA 割当理由"
  ],
  [
    "Direction",
    "运行方向",
    "Sens de marche",
    "進行方向"
  ],
  [
    "Reverser",
    "换向器",
    "Inverseur",
    "逆転器"
  ],
  [
    "Handle",
    "主控手柄",
    "Manipulateur",
    "主幹制御器"
  ],
  [
    "Brake hold",
    "制动保持",
    "Maintien du freinage",
    "ブレーキ保持"
  ],
  [
    "Driver",
    "司机",
    "Conducteur",
    "運転士"
  ],
  [
    "Mileage",
    "里程",
    "Point kilométrique",
    "キロ程"
  ],
  [
    "Speed",
    "速度",
    "Vitesse",
    "速度"
  ],
  [
    "Edge",
    "轨道边",
    "Arête",
    "軌道エッジ"
  ],
  [
    "Measured",
    "采样时间",
    "Mesure",
    "計測時刻"
  ],
  [
    "Operations log",
    "行车事件",
    "Journal d'exploitation",
    "運行ログ"
  ],
  [
    "Severity",
    "级别",
    "Niveau",
    "重要度"
  ],
  [
    "All events",
    "全部事件",
    "Tous les événements",
    "全イベント"
  ],
  [
    "Warnings",
    "警告",
    "Avertissements",
    "警告"
  ],
  [
    "Warning",
    "警告",
    "Avertissement",
    "警告"
  ],
  [
    "Info",
    "信息",
    "Information",
    "情報"
  ],
  [
    "Unallocated",
    "未分配",
    "Non attribué",
    "未割当"
  ],
  [
    "Observed occupancy",
    "已观测占用",
    "Occupation observée",
    "観測済み在線"
  ],
  [
    "Frozen / uncertain",
    "冻结／不确定",
    "Figé / incertain",
    "凍結／不確定"
  ],
  [
    "Shadow reservation",
    "影子预约",
    "Réservation en observation",
    "シャドー予約"
  ],
  [
    "MA unavailable",
    "MA 不可用",
    "MA indisponible",
    "MA 利用不可"
  ],
  [
    "No RailGraph data",
    "暂无轨道图数据",
    "Aucune donnée de réseau",
    "軌道図データなし"
  ],
  [
    "Select a train on the map or in the list.",
    "请选择列车",
    "Sélectionner un train",
    "列車を選択"
  ],
  [
    "Connecting",
    "连接中",
    "Connexion en cours",
    "接続中"
  ],
  [
    "Live",
    "实时",
    "En direct",
    "リアルタイム"
  ],
  [
    "Disconnected",
    "连接已断开",
    "Déconnecté",
    "切断"
  ],
  [
    "Live / SSE",
    "实时 / SSE",
    "Direct / SSE",
    "リアルタイム / SSE"
  ],
  [
    "Live / Poll",
    "实时 / 轮询",
    "Direct / interrogation",
    "リアルタイム / ポーリング"
  ],
  [
    "Live / Poll fallback",
    "实时 / 备用轮询",
    "Direct / interrogation de secours",
    "リアルタイム / 代替ポーリング"
  ],
  [
    "Disconnected / cached",
    "断开／缓存",
    "Déconnecté / cache",
    "切断／キャッシュ"
  ],
  [
    "Unavailable / cached",
    "不可用／缓存",
    "Indisponible / cache",
    "利用不可／キャッシュ"
  ],
  [
    "Events unavailable",
    "事件服务不可用",
    "Événements indisponibles",
    "イベント利用不可"
  ],
  [
    "Switch to light theme",
    "切换浅色模式",
    "Passer au thème clair",
    "ライトモードに切替"
  ],
  [
    "Switch to dark theme",
    "切换深色模式",
    "Passer au thème sombre",
    "ダークモードに切替"
  ],
  [
    "Fit the complete network in view",
    "显示完整路网",
    "Cadrer tout le réseau",
    "路線網全体を表示"
  ],
  [
    "Live railway map",
    "实时铁路地图",
    "Carte ferroviaire en direct",
    "リアルタイム鉄道地図"
  ],
  [
    "STCS RailGraph with live train positions",
    "STCS 轨道图及实时车位",
    "Graphe STCS et positions des trains",
    "STCS 軌道図と列車位置"
  ],
  [
    "Map zoom",
    "地图缩放",
    "Zoom de la carte",
    "地図ズーム"
  ],
  [
    "Zoom in",
    "放大",
    "Agrandir",
    "拡大"
  ],
  [
    "Zoom out",
    "缩小",
    "Réduire",
    "縮小"
  ],
  [
    "Map label size",
    "地图字号",
    "Taille des libellés",
    "地図の文字サイズ"
  ],
  [
    "Decrease label size",
    "减小字号",
    "Réduire les libellés",
    "文字を小さく"
  ],
  [
    "Increase label size",
    "增大字号",
    "Agrandir les libellés",
    "文字を大きく"
  ],
  [
    "Reset label size",
    "重置字号",
    "Réinitialiser les libellés",
    "文字サイズをリセット"
  ],
  [
    "Back to overview",
    "返回总览",
    "Retour à la vue d'ensemble",
    "一覧に戻る"
  ],
  [
    "Follow this train",
    "跟随此列车",
    "Suivre ce train",
    "列車を追尾"
  ],
  [
    "Cancel camera follow",
    "取消跟随",
    "Arrêter le suivi",
    "追尾を解除"
  ],
  [
    "Camera free",
    "自由视角",
    "Vue libre",
    "自由視点"
  ],
  [
    "Following",
    "正在跟随",
    "Suivi actif",
    "追尾中"
  ],
  [
    "Following / waiting for position",
    "跟随中／等待定位",
    "Suivi / attente de position",
    "追尾中／位置待ち"
  ],
  [
    "Railway operational events",
    "铁路行车事件",
    "Événements d'exploitation ferroviaire",
    "鉄道運行イベント"
  ],
  [
    "Switch",
    "道岔",
    "Aiguille",
    "分岐器"
  ],
  [
    "Close",
    "关闭",
    "Fermer",
    "閉じる"
  ],
  [
    "Operator token",
    "操作令牌",
    "Jeton opérateur",
    "操作トークン"
  ],
  [
    "Change switch",
    "转换道岔",
    "Manœuvrer l'aiguille",
    "分岐器を転換"
  ],
  [
    "Awaiting position",
    "等待定位",
    "En attente de position",
    "位置待ち"
  ],
  [
    "Unassigned",
    "未指定",
    "Non affecté",
    "未指定"
  ],
  [
    "Automatic",
    "自动驾驶",
    "Automatique",
    "自動運転"
  ],
  [
    "Manual",
    "人工驾驶",
    "Manuelle",
    "手動運転"
  ],
  [
    "No driver",
    "无司机",
    "Sans conducteur",
    "運転士なし"
  ],
  [
    "Unavailable",
    "不可用",
    "Indisponible",
    "利用不可"
  ],
  [
    "Graph mismatch",
    "轨道图版本不匹配",
    "Version du graphe différente",
    "軌道図バージョン不一致"
  ],
  [
    "Stale",
    "数据已过期",
    "Données périmées",
    "データ期限切れ"
  ],
  [
    "Running",
    "运行中",
    "En marche",
    "走行中"
  ],
  [
    "Stopped",
    "停车",
    "À l'arrêt",
    "停車"
  ],
  [
    "Shadow (unprotected)",
    "影子模式（无防护）",
    "Observation (sans protection)",
    "シャドー（防護なし）"
  ],
  [
    "Isolated",
    "列控切除",
    "Isolé",
    "ATP 開放"
  ],
  [
    "Bypass",
    "监督旁路",
    "Supervision contournée",
    "監視バイパス"
  ],
  [
    "Recovering",
    "恢复中",
    "Rétablissement",
    "復旧中"
  ],
  [
    "Not allocated",
    "未分配",
    "Non attribuée",
    "未割当"
  ],
  [
    "Forward",
    "前进",
    "Avant",
    "前進"
  ],
  [
    "Reverse",
    "后退",
    "Arrière",
    "後進"
  ],
  [
    "Neutral",
    "中立",
    "Neutre",
    "中立"
  ],
  [
    "Active",
    "已启用",
    "Actif",
    "有効"
  ],
  [
    "Off",
    "关闭",
    "Inactif",
    "無効"
  ],
  [
    "Handle input; brake hold can override traction",
    "手柄输入；制动保持可覆盖牵引指令",
    "Entrée du manipulateur ; le maintien du freinage peut inhiber la traction",
    "手柄入力。ブレーキ保持は力行を抑止します"
  ],
  [
    "SHADOW · no ATP",
    "影子模式 · ATP 不动作",
    "OBSERVATION · ATP inactif",
    "シャドー · ATP 非介入"
  ],
  [
    "MA unavailable / stale",
    "MA 不可用／已过期",
    "MA indisponible / périmée",
    "MA 利用不可／期限切れ"
  ],
  [
    "Occupants",
    "占用列车",
    "Trains occupants",
    "在線列車"
  ],
  [
    "Shadow reservations",
    "影子预约",
    "Réservations en observation",
    "シャドー予約"
  ],
  [
    "Ready",
    "就绪",
    "Prêt",
    "準備完了"
  ],
  [
    "Remote control disabled",
    "远程控制未启用",
    "Commande distante désactivée",
    "遠隔操作無効"
  ],
  [
    "Remote control requires HTTPS. Open SkyPCC through a secure connection.",
    "远程操作需要 HTTPS。请通过安全连接打开 SkyPCC。",
    "La commande à distance nécessite HTTPS. Ouvrez SkyPCC avec une connexion sécurisée.",
    "遠隔操作には HTTPS が必要です。安全な接続で SkyPCC を開いてください。"
  ],
  [
    "Conversion confirmed",
    "道岔转换已确认",
    "Manœuvre confirmée",
    "転換確認済み"
  ],
  [
    "Unconfirmed. Check actual point position.",
    "未确认，请检查道岔实际位置。",
    "Non confirmé. Vérifier la position réelle de l'aiguille.",
    "未確認。分岐器の実位置を確認してください。"
  ],
  [
    "Connection lost / unconfirmed",
    "连接中断／未确认",
    "Connexion perdue / non confirmé",
    "接続断／未確認"
  ],
  [
    "Awaiting confirmation",
    "等待确认",
    "En attente de confirmation",
    "確認待ち"
  ],
  [
    "No warnings",
    "暂无警告",
    "Aucun avertissement",
    "警告なし"
  ],
  [
    "No operational events",
    "暂无行车事件",
    "Aucun événement d'exploitation",
    "運行イベントなし"
  ],
  [
    "{n} active",
    "{n} 辆在线",
    "{n} actifs",
    "{n} 編成オンライン"
  ],
  [
    "{n} events",
    "{n} 条事件",
    "{n} événements",
    "{n} 件"
  ],
  [
    "{n} older events expired",
    "{n} 条旧事件已过期",
    "{n} anciens événements expirés",
    "過去 {n} 件が期限切れ"
  ],
  [
    "{n} m (shadow)",
    "{n} m（影子许可）",
    "{n} m (observation)",
    "{n} m（シャドー）"
  ],
  [
    "{n} m remaining",
    "剩余 {n} m",
    "{n} m restants",
    "残り {n} m"
  ],
  [
    "{n} s ago",
    "{n} 秒前",
    "Il y a {n} s",
    "{n} 秒前"
  ],
  [
    "Shadow EoA: {n} m remaining",
    "影子 EoA：剩余 {n} m",
    "EoA en observation : {n} m restants",
    "シャドー EoA：残り {n} m"
  ],
  [
    "Inspect switch {name}",
    "查看道岔 {name}",
    "Examiner l'aiguille {name}",
    "分岐器 {name} の詳細"
  ],
  [
    "Switch {name}",
    "道岔 {name}",
    "Aiguille {name}",
    "分岐器 {name}"
  ],
  [
    "Switch {name}: {from} → {to} ({reason}). Conversion completed.",
    "道岔 {name}：{from} → {to}（{reason}）。转换完成。",
    "Aiguille {name} : {from} → {to} ({reason}). Manœuvre terminée.",
    "分岐器 {name}：{from} → {to}（{reason}）。転換完了。"
  ],
  [
    "Possible switch run-through at {name}: observed {entry} entry, last confirmed position {position}. Inspect the switch.",
    "道岔 {name} 疑似挤岔：观测到从{entry}进入，上次确认位置为{position}。请检查道岔。",
    "Talonnage suspecté à l'aiguille {name} : entrée {entry}, dernière position confirmée {position}. Vérifier l'aiguille.",
    "分岐器 {name} で割出しの疑い：{entry}から進入、最終確認位置は{position}。分岐器を点検してください。"
  ],
  [
    "EB state entered ({reason}).",
    "已进入紧急制动状态（{reason}）。",
    "Freinage d'urgence engagé ({reason}).",
    "非常ブレーキ状態に移行（{reason}）。"
  ],
  [
    "Driver unavailable: {driver} ({reason}). Control revoked; EB commanded.",
    "司机失能：{driver}（{reason}）。控制权已收回，已下达紧急制动。",
    "Conducteur indisponible : {driver} ({reason}). Commande retirée ; freinage d'urgence demandé.",
    "運転士不在：{driver}（{reason}）。操作権を解除し、非常ブレーキを指令。"
  ],
  [
    "{driver} acquired control via /st drive. EB retained until handle input.",
    "{driver} 通过 /st drive 获得控制权。操作手柄前保持紧急制动。",
    "{driver} a pris la commande via /st drive. Freinage d'urgence maintenu jusqu'à l'action sur le manipulateur.",
    "{driver} が /st drive で操作権を取得。手柄操作まで非常ブレーキを保持。"
  ],
  [
    "{driver} released control ({reason}). EB commanded.",
    "{driver} 已释放控制权（{reason}）。已下达紧急制动。",
    "{driver} a rendu la commande ({reason}). Freinage d'urgence demandé.",
    "{driver} が操作権を解放（{reason}）。非常ブレーキを指令。"
  ]
];
  const codes = [
  [
    "STRAIGHT",
    "Straight",
    "直股",
    "Voie directe",
    "直線側"
  ],
  [
    "DIVERGING",
    "Diverging",
    "曲股",
    "Voie déviée",
    "分岐側"
  ],
  [
    "COMMON",
    "Common leg",
    "岔前端",
    "Branche commune",
    "共通側"
  ],
  [
    "UNKNOWN",
    "Unknown",
    "未知",
    "Inconnu",
    "不明"
  ],
  [
    "UNAVAILABLE",
    "Unavailable",
    "不可用",
    "Indisponible",
    "利用不可"
  ],
  [
    "VALID",
    "Valid",
    "有效",
    "Valide",
    "有効"
  ],
  [
    "AWAITING_POSITION",
    "Awaiting position",
    "等待定位",
    "En attente de position",
    "位置待ち"
  ],
  [
    "SOURCE_UNAVAILABLE",
    "Source unavailable",
    "数据源不可用",
    "Source indisponible",
    "データソース利用不可"
  ],
  [
    "GRAPH_CHANGED",
    "Graph changed",
    "轨道图已变更",
    "Graphe modifié",
    "軌道図変更"
  ],
  [
    "GRAPH_MISMATCH",
    "Graph mismatch",
    "轨道图不匹配",
    "Graphe incompatible",
    "軌道図不一致"
  ],
  [
    "UNLOCATED",
    "Unlocated",
    "未定位",
    "Non localisé",
    "未定位"
  ],
  [
    "STALE",
    "Stale",
    "已过期",
    "Périmé",
    "期限切れ"
  ],
  [
    "FROZEN",
    "Frozen",
    "冻结",
    "Figé",
    "凍結"
  ],
  [
    "UNCERTAIN",
    "Uncertain",
    "不确定",
    "Incertain",
    "不確定"
  ],
  [
    "OBSERVED_OCCUPIED",
    "Observed occupancy",
    "已观测占用",
    "Occupation observée",
    "観測済み在線"
  ],
  [
    "SHADOW_RESERVED",
    "Shadow reserved",
    "影子预约",
    "Réservé en observation",
    "シャドー予約"
  ],
  [
    "AVAILABLE",
    "Available",
    "可用",
    "Disponible",
    "利用可能"
  ],
  [
    "FREE",
    "Free",
    "空闲",
    "Libre",
    "空き"
  ],
  [
    "PENDING",
    "Pending",
    "处理中",
    "En cours",
    "処理中"
  ],
  [
    "QUEUED",
    "Queued",
    "已排队",
    "En file d'attente",
    "待機列"
  ],
  [
    "LOADING_CHUNKS",
    "Loading target chunks",
    "正在加载目标区块",
    "Chargement des chunks cibles",
    "対象チャンク読込中"
  ],
  [
    "WAITING_REGION",
    "Waiting for region ownership",
    "等待区域线程就绪",
    "Attente du thread régional",
    "リージョンスレッド待ち"
  ],
  [
    "REVALIDATING",
    "Rechecking position, occupancy and MA",
    "复核位置、占用及 MA",
    "Revérification position, occupation et MA",
    "位置・在線・MA を再確認"
  ],
  [
    "VERIFYING",
    "Verifying actual switch position",
    "确认道岔实际位置",
    "Vérification de la position réelle",
    "分岐器実位置の確認中"
  ],
  [
    "REJECTED",
    "Rejected",
    "已拒绝",
    "Refusé",
    "拒否"
  ],
  [
    "FAILED",
    "Failed",
    "失败",
    "Échec",
    "失敗"
  ],
  [
    "EXPIRED",
    "Expired",
    "已过期",
    "Expiré",
    "期限切れ"
  ],
  [
    "UNCONFIRMED",
    "Unconfirmed",
    "未确认",
    "Non confirmé",
    "未確認"
  ],
  [
    "COMPLETED",
    "Completed",
    "已完成",
    "Terminé",
    "完了"
  ],
  [
    "DISCONNECTED",
    "Disconnected",
    "掉线",
    "Déconnecté",
    "切断"
  ],
  [
    "DISMOUNTED",
    "Left the vehicle",
    "下车",
    "A quitté le véhicule",
    "降車"
  ],
  [
    "DRIVER_DIED",
    "Driver died",
    "司机死亡",
    "Conducteur décédé",
    "運転士死亡"
  ],
  [
    "SEAT_CHANGED",
    "Changed vehicle",
    "更换车辆",
    "Véhicule changé",
    "車両変更"
  ],
  [
    "SEAT_LOST",
    "No longer aboard",
    "已离开驾驶座",
    "N'est plus à bord",
    "運転席離脱"
  ],
  [
    "VEHICLE_REMOVED",
    "Vehicle removed",
    "车辆已移除",
    "Véhicule supprimé",
    "車両削除"
  ],
  [
    "SERVER_STOP",
    "Server stopping",
    "服务器停机",
    "Arrêt du serveur",
    "サーバー停止"
  ],
  [
    "EXPLICIT_RELEASE",
    "Explicit release",
    "主动释放",
    "Restitution explicite",
    "明示的解放"
  ],
  [
    "ADMIN_RELEASE",
    "Administrator release",
    "管理员释放",
    "Restitution administrateur",
    "管理者による解放"
  ],
  [
    "EB_INPUT",
    "Emergency brake input",
    "紧急制动输入",
    "Commande de freinage d'urgence",
    "非常ブレーキ入力"
  ],
  [
    "SWITCH_UNKNOWN",
    "Switch position unknown",
    "道岔位置未知",
    "Position d'aiguille inconnue",
    "分岐器位置不明"
  ],
  [
    "SWITCH_PENDING",
    "Switch conversion pending",
    "道岔转换待确认",
    "Manœuvre d'aiguille en cours",
    "分岐器転換確認待ち"
  ],
  [
    "NO_EXIT_CAPACITY",
    "Insufficient exit capacity",
    "出口容量不足",
    "Capacité de sortie insuffisante",
    "出口容量不足"
  ],
  [
    "FLEET_UNCERTAIN",
    "Fleet position uncertain",
    "存在不确定列车位置",
    "Position du parc incertaine",
    "列車位置に不確定あり"
  ],
  [
    "LOOKAHEAD_LIMIT",
    "Look-ahead limit",
    "达到前视距离",
    "Limite d'anticipation",
    "先読み距離上限"
  ],
  [
    "END_OF_TRACK",
    "End of track",
    "轨道尽头",
    "Fin de voie",
    "線路終端"
  ],
  [
    "MA_LIMIT",
    "MA distance limit",
    "达到 MA 距离上限",
    "Limite de distance MA",
    "MA 距離上限"
  ],
  [
    "NO_DRIVER",
    "No driver",
    "无司机",
    "Sans conducteur",
    "運転士なし"
  ],
  [
    "NOT_REQUESTED",
    "MA not requested",
    "未申请 MA",
    "MA non demandée",
    "MA 未要求"
  ],
  [
    "RELEASED",
    "Released",
    "已释放",
    "Libéré",
    "解放済み"
  ],
  [
    "ISOLATED",
    "Isolated",
    "列控切除",
    "Isolé",
    "ATP 開放"
  ],
  [
    "OCCUPIED",
    "Occupied",
    "已占用",
    "Occupé",
    "在線"
  ],
  [
    "RESERVED",
    "Reserved",
    "已预约",
    "Réservé",
    "予約済み"
  ],
  [
    "CONFLICT",
    "Conflict",
    "冲突",
    "Conflit",
    "競合"
  ],
  [
    "LOCAL_AUTH_REQUIRED",
    "Operator authorization required",
    "需要操作授权",
    "Autorisation opérateur requise",
    "操作認証が必要"
  ],
  [
    "CONTROL_AUTH_REQUIRED",
    "Operator token required or incorrect",
    "需要正确的操作令牌",
    "Jeton opérateur requis ou incorrect",
    "正しい操作トークンが必要です"
  ],
  [
    "INVALID_REQUEST",
    "Invalid request",
    "请求无效",
    "Requête invalide",
    "無効な要求"
  ],
  [
    "COVERAGE_UNCONFIRMED",
    "Coverage unconfirmed",
    "覆盖尚未确认",
    "Couverture non confirmée",
    "カバレッジ未確認"
  ],
  [
    "POSITION_MISMATCH",
    "Position mismatch",
    "位置不匹配",
    "Position différente",
    "位置不一致"
  ],
  [
    "LOCKED",
    "Locked",
    "已锁闭",
    "Verrouillé",
    "鎖錠中"
  ]
];
  codes.push(...[["AMBIGUOUS_EXIT","Ambiguous exit","出口不唯一","Sortie ambiguë","出口不確定"],["ARCHIVED_UNLOCATED","Archived, unlocated","已归档／未定位","Archivé, non localisé","保存済み・未定位"],["AWAITING_COVERAGE","Awaiting coverage","等待覆盖确认","En attente de couverture","カバレッジ確認待ち"],["BUSY","Busy","忙碌","Occupé","処理中"],["CONTINUE","Continue","继续","Continuer","続行"],["DECLARE_DRIVE","Declare driving control","请先声明驾驶权","Prendre la commande","操作権の取得が必要"],["DIRECTION_CHANGED","Direction changed","运行方向已变更","Sens modifié","方向変更"],["EOA_OVERRUN","EoA overrun","冒进 EoA","Dépassement de l'EoA","EoA 超過"],["FROZEN_IN_COVERAGE","Frozen within coverage","覆盖区内冻结","Figé dans la zone couverte","対象区間内で凍結"],["GRAPH_GAP","Graph gap","轨道图缺口","Discontinuité du graphe","軌道図の欠落"],["ID_CONFLICT","Request ID conflict","请求 ID 冲突","Conflit d'identifiant","要求 ID 競合"],["IDLE","Idle","空闲","Au repos","待機"],["INACTIVE","Inactive","未活动","Inactif","非活動"],["INVALID","Invalid","无效","Invalide","無効"],["LIVE_IN_COVERAGE","Live within coverage","覆盖区内实时定位","Localisé dans la zone couverte","対象区間内で定位"],["LOOP_LIMIT","Loop limit","循环搜索限制","Limite de boucle","ループ探索上限"],["MA_CONFLICT","MA conflict","MA 冲突","Conflit de MA","MA 競合"],["MA_DISTANCE_LIMIT","MA distance limit","MA 距离上限","Limite de distance MA","MA 距離上限"],["NO_PROVIDER","Service provider unavailable","服务提供方不可用","Fournisseur indisponible","サービス提供元なし"],["NOT_SWITCH","Not a switch","目标不是道岔","Ce n'est pas une aiguille","分岐器ではありません"],["OCCUPIED_OR_UNCERTAIN","Occupied or uncertain","已占用或不确定","Occupé ou incertain","在線または不確定"],["OUTSIDE_COVERAGE","Outside coverage","覆盖区外","Hors couverture","対象区間外"],["PATH_BUDGET","Path search limit","寻路预算上限","Limite de recherche","経路探索上限"],["POINT_BUSY","Switch busy","道岔忙碌","Aiguille occupée","分岐器使用中"],["POSITION_REQUIRED","Position required","需要目标位置","Position requise","位置指定が必要"],["POSITION_UNCERTAIN","Position uncertain","位置不确定","Position incertaine","位置不確定"],["RECOVERING","Recovering","恢复中","Rétablissement","復旧中"],["REJECTED_REVALIDATION","Revalidation rejected","复核未通过","Revérification refusée","再確認で拒否"],["REQUESTED","Requested","已申请","Demandé","要求済み"],["RESERVED_SHADOW","Shadow reservation","影子预约","Réservation en observation","シャドー予約"],["RESOURCE_CONFLICT","Resource conflict","资源冲突","Conflit de ressources","リソース競合"],["RESOURCES_NOT_IN_GRAPH","Resources absent from graph","图中缺少资源","Ressources absentes du graphe","軌道図にリソースなし"],["SERVICE_STOPPED","Service stopped","服务已停止","Service arrêté","サービス停止"],["SHADOW","Shadow (unprotected)","影子模式（无防护）","Observation (sans protection)","シャドー（防護なし）"],["STARTING","Starting","启动中","Démarrage","起動中"],["SWITCH_BLOCKED","Switch blocked","道岔受阻","Aiguille bloquée","分岐器支障"],["SWITCH_LOCK_DISTANCE","Switch locking distance limit","达到道岔锁定距离","Limite de verrouillage des aiguilles","分岐器鎖錠距離上限"],["SWITCH_LOOKAHEAD_DISTANCE","Switch look-ahead limit","达到道岔前视距离","Limite d'anticipation des aiguilles","分岐器先読み距離上限"],["SWITCH_MA_DISTANCE","Switch MA distance limit","达到道岔 MA 分配距离","Limite MA à l'aiguille","分岐器 MA 距離上限"],["TRACK_END","End of track","轨道尽头","Fin de voie","線路終端"],["UNALLOCATED","Unallocated","未分配","Non attribué","未割当"],["UNAVAILABLE_OR_GRAPH_CHANGED","Unavailable or graph changed","不可用或轨道图已变更","Indisponible ou graphe modifié","利用不可または軌道図変更"],["WAITING","Waiting","等待中","En attente","待機中"],["ALLOCATED_SHADOW","Shadow MA allocated","影子 MA 已分配","MA d'observation attribuée","シャドー MA 割当済み"],["FAILED_INCOMPATIBLE_STF","Incompatible STF","STF 版本不兼容","STF incompatible","STF 非互換"],["FAILED_STF_ERROR","STF error","STF 执行错误","Erreur STF","STF エラー"],["BALISE","Balise","应答器","Balise","地上子"],["SWITCH","Switch","道岔","Aiguille","分岐器"],["STATION","Station","车站","Gare","駅"],["SIGNAL","Signal","信号","Signal","信号機"],["ORIGIN","Mileage origin","里程原点","Origine kilométrique","キロ程起点"],["END","Line end","线路终点","Fin de ligne","路線終点"],["MARKER","Marker","线路标记","Repère","線路標識"],["NORTH","North","北","Nord","北"],["SOUTH","South","南","Sud","南"],["EAST","East","东","Est","東"],["WEST","West","西","Ouest","西"]]);
  codes.push(...[["SERVICE_UNAVAILABLE","Service unavailable","服务不可用","Service indisponible","サービス利用不可"],["AUTO_APPROACH","Automatic approach","列车自动接近","Approche automatique","列車自動接近"],["CONTROL_OR_RESTORE","Control or restoration","操作或状态恢复","Commande ou rétablissement","操作または状態復元"],["OBSERVED_TRAILING_ENTRY","Observed trailing entry","观测到岔后进入","Entrée en talon observée","背向進入を観測"],["OBSERVED","Observed","已观测","Observé","観測済み"],["PCC_CONTROL","PCC command","PCC 操作","Commande PCC","PCC 操作"],["FAILED_CHUNK_LOAD","Chunk loading failed","区块加载失败","Échec du chargement des chunks","チャンク読込失敗"],["FAILED_CHUNK_NOT_GENERATED","Chunk not generated","区块尚未生成","Chunk non généré","チャンク未生成"],["FAILED_SCHEDULER","Scheduling failed","调度失败","Échec de planification","スケジュール失敗"],["REJECTED_LOCAL_VEHICLE","Vehicle near switch","道岔附近存在车辆","Véhicule près de l'aiguille","分岐器付近に車両あり"],["REJECTED_POSITION_OR_STATE","Position or state changed","位置或状态已变化","Position ou état modifié","位置または状態変更"],["REJECTED_POSITION_OR_WORLD","Position or world mismatch","位置或世界不匹配","Position ou monde différent","位置またはワールド不一致"],["REJECTED_STATE_OR_LOCK","State changed or switch locked","状态已变化或道岔已锁闭","État modifié ou aiguille verrouillée","状態変更または分岐器鎖錠"],["REJECTED_SWITCH_REMOVED","Switch removed","道岔已移除","Aiguille supprimée","分岐器削除"],["SWITCH_CHANGED","Switch position changed","道岔位置变化","Position d'aiguille modifiée","分岐器位置変更"],["SWITCH_RUN_THROUGH_SUSPECTED","Suspected switch run-through","疑似挤岔","Talonnage suspecté","割出しの疑い"]]);
  codes.push(...[["VALIDATING","Validating route","正在核验进路","Vérification du parcours","進路確認中"],["NO_PENDING_SR","No pending SR request","没有待审批的 SR 申请","Aucune demande SR en attente","承認待ちの SR 要求なし"],["INVALID_TARGET","Invalid SR target","SR 目标无效","Cible SR invalide","SR 目標が無効"],["STOP_FIRST","Stop the train first","请先停车","Arrêtez d'abord le train","先に停止してください"],["SR_TARGET_TOO_FAR","SR target too distant","SR 目标超出距离上限","Cible SR trop éloignée","SR 目標が遠すぎます"],["TARGET_UNREACHABLE","Target unreachable in rail graph","轨道图中目标不可达","Cible inaccessible dans le graphe","軌道図上で目標に到達できません"],["ROUTE_MISMATCH","Safe path differs from SR target route","安全进路与 SR 目标不一致","Le parcours sûr diffère de la cible SR","安全な進路が SR 目標と一致しません"],["ROUTE_UNAVAILABLE","No safe SR route currently available","当前无可分配的安全 SR 进路","Aucun parcours SR sûr disponible actuellement","現在、安全な SR 進路を割り当てられません"],["REQUEST_ID_CONFLICT","Request ID conflict","请求编号冲突","Conflit d'identifiant de requête","要求 ID 競合"]]);
  rows.push(...[["Map layers","地图图层","Couches de carte","地図レイヤー"],["Infrastructure devices","工务设备与里程","Équipements et kilométrage","工務設備・里程"],["SAL devices","ATO-Lite设备","Équipements ATO-Lite","ATO-Lite設備"],["Live trains and MA","实时列车与MA","Trains et MA en direct","列車・MA実況"],["Enter route editor","进入运营线路编辑模式","Ouvrir l’éditeur de lignes","運行路線編集を開始"],["Operating route editor","运营线路编辑","Éditeur de lignes","運行路線編集"],["Edit selected route","编辑所选线路","Modifier la ligne choisie","選択路線を編集"],["Exit editor","退出编辑模式","Quitter l’éditeur","編集を終了"],["New route name","新线路名称","Nom de nouvelle ligne","新規路線名"],["Create draft","创建草稿","Créer un brouillon","草稿を作成"],["Bound depots (at least one)","绑定车辆段（至少一个）","Dépôts liés (au moins un)","所属基地（最低1箇所）"],["Initial direction","初始运行方向","Sens initial","初期進行方向"],["Click a balise, track segment or matching SAL station to append a visit. Existing signs are not rewritten.","点击应答器、轨道段或本线路SAL车站添加路径点；不会改写游戏中的牌子。","Cliquer une balise, un segment ou une station SAL de cette ligne. Les panneaux restent inchangés.","応答子・線路区間・当路線SAL駅をクリックして追加。実標識は書き換えません。"],["Save draft","保存草稿","Enregistrer le brouillon","草稿を保存"],["Validate draft","验证草稿","Vérifier le brouillon","草稿を検証"],["Publish version","发布新版本","Publier une version","新版を公開"],["Retire route","停用线路","Désactiver la ligne","路線を休止"],["Delete route","删除线路","Supprimer la ligne","路線を削除"],["Editing frozen","编辑已冻结","Édition gelée","編集凍結中"],["Both editors are frozen. Choose a proposal or discard pending edits; resolution does not publish.","两侧编辑均已冻结。选择保留的方案，或放弃待存修改；解消冲突不会自动发布。","Les deux côtés sont gelés. Choisir une proposition ou abandonner les modifications ; aucune publication automatique.","両側の編集を凍結。採用案または未保存変更の破棄を選択。自動公開はしません。"],["Resolve conflict","人工解消冲突","Résoudre le conflit","競合を手動解決"],["Authenticate","验证Token","Authentifier","認証"],["Retired","已停用","Désactivée","休止中"],["Dwell seconds","停站秒数","Secondes d’arrêt","停車秒数"],["Reverse after stop","停站后折返","Rebrousser après l’arrêt","停車後に折返し"],["Discard both pending edits","放弃双方待存修改","Abandonner les deux propositions","双方の未保存案を破棄"],["Select a route or create a draft","选择线路开始编辑，或创建新草稿","Choisir une ligne ou créer un brouillon","路線を選択、または草稿を新規作成"],["Choose a track device or matching station","请点选轨道设备或本线路车站","Choisir un équipement ou une station de cette ligne","軌道設備または当路線の駅を選択"],["Station belongs to another route","此车站牌绑定另一线路，请先在游戏中调整归属","Station liée à une autre ligne ; modifier son panneau en jeu","別路線の駅です。実標識の所属を先に調整してください"],["Several routes use this device; choose a route","此设备经过多条线路，请选择要查看的线路","Plusieurs lignes utilisent cet équipement ; choisir une ligne","複数路線が通過します。対象路線を選択してください"],["Control authentication required","需要有效的控制Token","Jeton de contrôle valide requis","有効な操作トークンが必要"],["Edit unconfirmed; inspect saved state before retrying","编辑结果尚未确认，请核对已保存状态后再操作","Édition non confirmée ; vérifier l’état enregistré avant de réessayer","編集未確認。保存状態を確認してから再操作してください"],["Close this edit before selecting another route","请先退出当前编辑，再选择另一线路","Fermer cette édition avant de choisir une autre ligne","現在の編集を終了してから別路線を選択"],["Confirm route retirement or deletion?","确认停用或删除所选线路？","Confirmer la désactivation ou suppression ?","選択路線を休止または削除しますか？"]]);
  codes.push(...[["EDIT_FROZEN","Editing frozen","编辑已冻结","Édition gelée","編集凍結中"],["CONCURRENT_EDIT","Concurrent editing detected; both sides frozen","检测到并发编辑，两侧均已冻结","Édition concurrente : les deux côtés sont gelés","同時編集を検出、両側を凍結"],["STALE_REVISION_FROZEN","Stale draft version; editing frozen","草稿版本已过期，编辑冻结","Version périmée ; édition gelée","草稿版が古いため編集凍結"],["DEPOT_REQUIRED","Bind at least one depot","至少绑定一个车辆段","Lier au moins un dépôt","基地を最低1箇所指定"],["DEPOT_NOT_FOUND","Bound depot is unavailable","绑定的车辆段不存在","Dépôt lié introuvable","指定基地がありません"],["SAVE_FIRST","Save this draft before validation","请先保存草稿再验证","Enregistrer avant vérification","検証前に草稿を保存"],["VALIDATE_FIRST","Validate the saved draft before publishing","请先验证已保存的草稿","Vérifier le brouillon enregistré avant publication","保存済み草稿の検証が必要"],["EDIT_SESSION_REQUIRED","Begin a new edit session","请重新进入此线路的编辑会话","Ouvrir une nouvelle session d’édition","新しい編集セッションが必要"],["LINE_IN_USE","Route has active tasks; retire it instead","线路仍有任务，请先停用或结束任务","Tâches actives ; désactiver d’abord","実行中タスクあり。先に休止してください"],["RESOLVED","Conflict resolved; nothing published","冲突已解消，未自动发布","Conflit résolu sans publication","競合解決済み、自動公開なし"],["CREATED","Draft created","草稿已创建","Brouillon créé","草稿作成済み"],["EDITING","Editing session started","编辑会话已开启","Session ouverte","編集開始"],["UPDATE","Pending proposal updated; not saved","待存方案已更新，尚未保存","Proposition modifiée, non enregistrée","編集案更新済み、未保存"],["SAVE","Draft saved; published version unchanged","草稿已保存，发布版未改变","Brouillon enregistré, publication inchangée","草稿保存済み、公開版は維持"],["VALIDATE","Draft validated","草稿验证通过","Brouillon vérifié","草稿検証済み"],["PUBLISH","New version published; existing tasks unchanged","新版本已发布，既有任务保持原版","Version publiée, tâches existantes inchangées","新版公開済み、既存タスクは旧版維持"],["RETIRE","Route retired; existing tasks retained","线路已停用，既有任务保留","Ligne désactivée, tâches conservées","路線休止、既存タスク維持"],["EDIT_CLOSED","Editing closed","编辑会话已关闭","Édition fermée","編集終了"],["DELETED","Route deleted","线路已删除","Ligne supprimée","路線削除済み"],["LINE_EXISTS","Route name already exists","线路名已存在","Nom de ligne déjà utilisé","路線名が存在します"],["STATION_ROUTE_MISMATCH","Station belongs to another route","车站绑定其他线路","Station d’une autre ligne","別路線の駅です"],["REVERSE_REQUIRES_STATION","Reversal must occur at a station","折返必须设在车站","Rebroussement en station uniquement","折返しは駅のみ"],["AUTHENTICATED","Editor authenticated","编辑权限验证通过","Éditeur authentifié","編集認証済み"]]);
  rows.push(["Cancel","取消","Annuler","取消"]);
  rows.push(["Closed draft","闭环草稿","Brouillon bouclé","閉環草稿"]);
  rows.push(
    ['Original cause: {reason}','原始原因：{reason}','Cause initiale : {reason}','最初の原因：{reason}'],
    ['Automatic route tracking failed. Brakes held; approve SR segments to guide it home.','自动线路跟踪失效，已保持制动；请逐段批准SR引导回库。','Suivi automatique indisponible. Freinage maintenu ; autoriser des segments SR pour le retour.','自動経路追跡に失敗。制動保持中。SR区間を承認して入庫を誘導してください。'],
    ['Remove visit','删除本次访问','Supprimer la visite','訪問を削除'],
    ['Drag to reorder; use arrow keys for keyboard sorting','拖动排序；键盘可用上下方向键调整','Glisser pour réordonner ; flèches au clavier','ドラッグで並べ替え。キーボードは上下キー'],
    ['Problem segment: #{from} {start} → #{to} {end}','问题区间：第{from}点 {start} → 第{to}点 {end}','Segment en défaut : nº{from} {start} → nº{to} {end}','問題区間：第{from}点 {start} → 第{to}点 {end}'],
    ['Only the first failing segment is shown; fix it and validate again.','当前列出首个失败区间；修正后请再次验证。','Seul le premier segment en défaut est affiché ; corriger puis vérifier à nouveau.','最初の失敗区間を表示しています。修正後に再検証してください。']
  );
  const catalog = Object.fromEntries(rows.map(([en, zh, fr, ja]) => [en, {en, zh, fr, ja}]));
  catalog['Poste de commande centralisée'].en = 'Centralized traffic control centre';
  codes.push(
    ['SINGLE_ENDED','Single-ended','单端','Accès à une extrémité','片端出入'],
    ['DOUBLE_ENDED','Double-ended','双端','Accès aux deux extrémités','両端出入'],
    ['STORAGE_BOUNDARY_UNKNOWN','Storage boundary unknown','库位边界未确认','Limites de garage inconnues','留置境界未確認'],
    ['STORAGE_NO_EXIT','No storage entrance','没有出入口','Aucun accès','出入口なし'],
    ['STORAGE_REVERSE_EDGE_UNKNOWN','Reverse graph edge unknown','缺少双向轨道图连接','Connexion inverse inconnue','逆方向接続未確認'],
    ['STORAGE_DUPLICATE_POSITION','Overlapping storage markers','库位停车点重叠','Positions de garage superposées','留置位置重複'],
    ['STORAGE_LOOP_OR_LIMIT','Storage loop or search limit','库位股道成环或搜索超限','Boucle ou limite de recherche','環状または探索上限'],
    ['STORAGE_LOOP','Storage track loop','库位股道成环','Voie de garage en boucle','留置線が環状'],
    ['STORAGE_LOCATION_UNKNOWN','Storage position unknown','库位定位不确定','Position de garage inconnue','留置位置不明'],
    ['STORAGE_TOPOLOGY_UNCERTAIN','Storage topology uncertain','股道拓扑故障或未确认','Topologie de garage incertaine','留置線トポロジー未確認']
  );
  codes.push(['DISPATCH_QUEUED','Queued','等待派车','En attente','配車待ち'],['DISPATCH_ASSIGNED','Assigned','已派车','Affecté','配車済み'],['DISPATCH_REUSED','Reused','复用站台列车','Véhicule réutilisé','停車中の車両を再利用'],['DISPATCH_REJECTED','Rejected','未能派车','Non affecté','配車不可'],['DISPATCH_MERGED','Merged','已合并接客请求','Demande regroupée','迎車要求を統合'],['DISPATCH_CANCELLED','Cancelled','已取消','Annulé','取消済み']);
  const codeKeys = {};
  codes.push(
    ['存在多条路径，请追加道岔/应答器绑定','Multiple paths; add a switch/balise visit','存在多条路径，请追加道岔/应答器绑定','Plusieurs chemins ; ajouter une aiguille/balise','複数経路があります。分岐器・応答子を追加してください'],
    ['路径不通或方向不符','No path or incompatible direction','路径不通或方向不符','Aucun chemin ou sens incompatible','経路不通または方向不一致'],
    ['回到首站时方向不符，需显式折返','Return direction differs; specify a reversal','回到首站时方向不符，需显式折返','Sens de retour incompatible ; préciser un rebroussement','始発到着方向が不一致。折返しを指定してください']
  );
  codes.push(
    ['WAITING_TR','Waiting for onboard Trip','等待车端确认 TR','Attente du Trip embarqué','車上 TR 確認待ち'],
    ['REVOKED_TR','MA revoked; onboard TR confirmed','MA 已撤销，车端已确认 TR','MA révoquée ; TR confirmé','MA 取消・車上 TR 確認済み'],
    ['DISPATCHER_REVOKED','Dispatcher revoked MA; Trip','调度员撤销 MA，进入 TR','MA révoquée par le régulateur ; TR','指令員による MA 取消・TR'],
    ['DISPATCHER_HOLD','Dispatcher brake hold','调度停车保持','Maintien à l’arrêt par le régulateur','指令による停止保持'],
    ['WITHDRAWING_MA','Withdrawing MA before switch change','转岔前正在收回 MA','Retrait de MA avant manœuvre','転換前の MA 撤回中']
  );
  for (const [code, en, zh, fr, ja] of codes) {
    codeKeys[code] = 'code:' + code;
    catalog['code:' + code] = {en, zh, fr, ja};
  }
  function normalize(value) {
    const base = String(value || '').toLowerCase().split('-')[0];
    return languages.includes(base) ? base : 'en';
  }
  let language;
  try { language = normalize(localStorage.getItem('skypcc.language') || navigator.language); }
  catch (_) { language = normalize(navigator.language); }
  function t(key, values = {}) {
    const text = catalog[key]?.[language] ?? key;
    return text.replace(/\{(\w+)\}/g, (match, name) => Object.hasOwn(values, name) ? String(values[name]) : match);
  }
  function code(value) {
    if (value == null || value === '') return '--';
    const raw = String(value);
    return codeKeys[raw.toUpperCase()] ? t(codeKeys[raw.toUpperCase()]) : raw;
  }
  function apply() {
    document.documentElement.lang = language === 'zh' ? 'zh-CN' : language;
    document.querySelectorAll('[data-i18n]').forEach(el => { el.textContent = t(el.dataset.i18n); });
    document.querySelectorAll('[data-i18n-title]').forEach(el => { el.title = t(el.dataset.i18nTitle); });
    document.querySelectorAll('[data-i18n-aria]').forEach(el => { el.setAttribute('aria-label', t(el.dataset.i18nAria)); });
  }
  function set(value) {
    language = normalize(value);
    try { localStorage.setItem('skypcc.language', language); } catch (_) { /* Optional storage. */ }
    apply();
  }
  window.PccI18n = { t, code, apply, set, get language() { return language; }, catalog, languages };
})();
