# SkyRail Suite — 日本語詳細マニュアル

**Licensing (2026-12-02): STF/STA — MIT; STCS/SAL/SkyPCC — AGPL-3.0-only.** [Scope / 许可范围](../LICENSES.md).

**[2026-12-01 · STCS 4.4.4 / STF 5.1.14]** 正式なコマンドは `/stcs admin active true|false`。`enforce` は互換別名です。`false` で RECOVERING に入り、停車後に対象のチャネルを有効化します。保存状態 `ACTIVE` は不変です。

**[修正 · STCS4.4.2 · 2026-11-29]** 読み込み済みチャンクのみを走査します。未読み込み境界や走査上限では既存接続を保持し、診断だけでは図の版を更新しません。経路全体の依存関係が不変なら MA 要求・予約・方向を維持します。実際の断線と保護条件は引き続き有効です。 [Details / 详细规则](doc/SCOPED-GRAPH-UPDATES.en.md)

**[修正／追加 · 2026-11-29 · STA2.10.3 / STF5.1.10 / SAL0.9.7]** 通常の待機は既存の停止目標を維持し、設定された曲線で減速します。強制停止時は内部速度と古い移動目標を同期し、各車両が実際の停止を報告します。有効な帰庫経路と MA があり、競合がなければ継続運転して MA を更新します。実際の折返しには停止が必要です。MA、EoA、TIMS、TR/PT、占有保護は維持します。 [Details / 详细规则](doc/BRAKING-AND-HARD-STOP.en.md)

**[修正／追加 · 2026-11-29 · STF5.1.9 / SAL0.9.6 / PCC2.7.2]** 観測取得後の時刻で検証し、駅での初回折返し時に新観測を未来扱いする誤判定を修正。車体と運転意図は同じ観測を使用。終端は末辺から補間し、小数誤差による空サンプルを回避。待機・意図利用不可の理由を表示し、停止・TIMS・TR/PT・MA条件は維持。 [Details / 详细规则](doc/TURNBACK-OBSERVATION.en.md)

**[追加／修正 · 2026-11-28 · SAL0.9.5 / STF5.1.8 / STA2.10.2 / PCC2.7.1]** 再起動時に庫内停止中心を再計算。移動は自検・新MA取得後に行い、収まらなければ別の有効庫位を選択。単純な最短経路を優先し、折返しはSTA報告の列車後端離隔を確保。PCCに読取専用の運転意図・区間方向・折返点を表示し、期限切れ情報を隠す。工務レイヤーを切ると線路線も非表示。TIMS・TR/PT・占有保護は維持。 [Details / 详细规则](doc/DEPOT-RESTART-AND-INTENT.en.md)

**[修正 · SAL0.9.4 · 2026-11-28]** 新経路要求が旧経路の心拍待ち時間に阻まれ続ける不具合を修正。検証済みの最新要求を非同期応答中も保持し、旧操作完了後に優先送信。同時要求は一つ、同一経路は静かな更新のみ、拒否後の再試行間隔は維持。STCS/STA、図版・リセット境界、占有と保護は維持。 [Details / 详细规则](doc/SAL-AUTHORITY-TRANSITION.en.md)

**[修正／追加 · 2026-11-28 · STF 5.1.7 / SAL 0.9.3 / STCS 4.4.1 / STA 2.10.1]** 手動引継ぎ時に残存する自動属性を解除。SALタスクがなくても自動状態が残る車両は、管理者が停止・旧MA撤回を確認してoverride可能。TIMSとTR/PTは維持。stop/resume/finish/overrideは列車名と前方一致のTab補完に対応し、UUIDも使用可能。STCSの列車指定も同様。設備・競合グループIDは変更なし。/stcs automatic <列車名>とSAL状態に読取専用の経路終端診断を追加。 [Details / 详细规则](doc/MANUAL-CONTROL-STATE.en.md)

**[修正 · SAL 0.9.2 · 2026-11-28]** 表示済み確認コードを元の30秒以内で観測欠落・古い観測・一時的車体未確認から保護。クリック時には最新の全車停止証拠を必要とします。実際の移動・位置逸脱・運転権や保護の変更は取消。元の隣接留置位置を優先し、エラーと /sal info に期限・再発行・移動・運転権の理由と残り時間を表示。コードは公開せず、0.9.1も含みます。 [Details / 详细规则](doc/SAL-HANDOVER-RECEIPT.en.md)

**[修正 · SAL 0.9.1 · 2026-11-28]** 確認後の /st release でも IDLE に残る回执・運転士スナップショット間の競合を修正。元の運転権の新鮮な明示的解放回执を待ち、未来・確認前の回执で同意を消費しません。操作30秒、回执1500msは維持。不在を同意とせず、実際の保護は解除しません。/sal info に移管進捗を追加。 [Details / 详细规则](doc/SAL-HANDOVER-RECEIPT.en.md)

**[追加／修正 · 2026-11-28 · STA 2.10.0 / STCS 4.4.0 / SAL 0.9.0 / PCC 2.7.0]** STCS が自動列車の予約待ち循環を検出し、既定5秒（設定可）の全列車連続停止後、SAL が STA 経由で旧 MA を撤回して一列車ずつ通行順を与えます。後着列車は次組待ち、全車体と予約の解放後に交代。区域内車体・実故障・グラフ変更時は保持します。PCC に進捗表示を追加。同車の過去の転轍器ロックは確認停止・撤回を経て解除し、他車のロックは解除しません。 [Details / 详细规则](doc/TRAFFIC-COMPETITION.en.md)

**[追加／修正 · 2026-11-28 · STF 5.1.6 / SAL 0.8.2]** 一時的 TIMS トリップの原因を確認後も保持し、CONFIRMED でも TR に残る列車の自動復帰を修正。独立した ATP/TR、PT、実故障は解除しません。手動運転権と旧 SAL 許可の撤回を確認後、当該列車の古いタスクを整理して車庫移管の案内を再開。他列車とは独立です。読み取り専用 /sal info で八ブロック以内の登録看板、接続、付近の列車、移管拒否理由を表示します。 [Details / 详细规则](doc/SAL-RECOVERY-DIAGNOSTICS.en.md)

**[追加／変更 · 2026-11-27 · STA 2.9.3 / STF 5.1.5 / SAL 0.8.1]** SHADOW／BYPASS の手動列車も車庫で移管申請できます。運転士の確認後、明示的な `/st release` により ACTIVE（active）へ切り替え、SAL 待機に入ります。実際の TIMS 故障、TR/PT、指令保留、隔離は自動解除しません。再起動時は新版の保存証拠、連続二秒の最新状態確認、旧許可の撤回が必要です。留置車は待機へ、運行中だった列車は新たな許可を申請し帰庫してから待機へ戻ります。旧 MA・反転指令は再実行しません。旧保存形式からの初回更新では点検後に一度手動移管してください。 [Details / 详细规则](doc/SAL-ENFORCE-AND-RESTART.en.md)

**[追加／修正 · SAL 0.8.0 / STF 5.1.4 · 2026-11-26]** 入庫移管通知の再送・期限切れコード更新と停止閾値の統一。出庫迎車と入庫は途中折返しに対応した分割経路を共用し、STCSのMA解放確認後にSTAで換向します。チャンク待機中は手動力行段を保持し、実牽引は禁止します。 [Details](doc/SAL-MANEUVERS-AND-HANDOVER.en.md)

**[修正 · SAL 0.7.7 / STCS 4.3.6 · 2026-11-26]** 同時入庫でも選定済み進路・庫位を保持し、一時的競合は STCS の MA で待機・再開します。自動転轍で他列車の MA を取り消しません。庫位空間・留置車障害・実際の故障検査は維持。 [Concurrent returns](doc/SAL-RETURN-TRAFFIC.en.md)

**[変更 · STF 5.1.3 · 2026-11-26]** 自動運転の固定 P2/B4 を変更。発車は既定 P4、目標速度付近で力行を弱め、常用制動 B6、停車保持 B7。上限段は設定可能。MA・ATP・TIMS・車両制限は維持します。 [Automatic cab handles](doc/AUTOMATIC-DRIVING-HANDLES.en.md)

**[修正 · SAL0.7.6 · 2026-11-26]** 入庫待機・庫位再確認中も既承認進路を更新し1500ms失効を防止。既定2秒は目標を保持し、車体経路の一時不明をトポロジー変更としません。継続不明はFAULT、実際の空間・庫位変更は停車後に再選択。詳細理由と配車履歴の区分を追加。 [Return rechecks](doc/SAL-RETURN-RECHECK.en.md)

**[追加／修正 · 2026-11-26 · SAL0.7.6 / PCC2.6.4]** 線路座標と方向を同一STF観測に統一。定位不確実時は即制動し既定2秒再確認。境界0.75ブロック・投影1.5ブロックの有限設定に対応。独立観測で別分岐を確認すれば早期に復旧へ移行。MAは新設・拡張しません。元の障害を保存し/sal statusとPCC本文に表示します。 [Localisation policy](doc/SAL-LOCALISATION-TOLERANCE.en.md)

**[追加／修正 · 2026-11-26]** STA2.9.2 / STF5.1.2 / SAL0.7.6：管理者の /sal override <列車名またはUUID> は制動・MA撤回確認後にSALを解除し、手動状態を保持。完了後 /st drive。車体占有・TIMS・TR/PTは維持。勾配定位はSTFからSTA経由の実railXYZを使用し、実体座標の切り捨てを廃止。 [Override/slope contract](doc/SAL-OVERRIDE-AND-SLOPES.en.md)

**[追加 · SAL0.7.6 · 2026-11-26]** 配車要求に車両別の候補除外、正逆方向経路、迎車上限、他車の古い観測・車体不明・図外位置、障害辺、計算結果失効の理由を追加。既存保護は緩和せず、他車のTIMS保持だけでは全体を遮断しません。診断件数は有限で、既存PCCの理由欄に表示します。

**[変更 · SAL0.7.6 / PCC2.6.4 · 2026-11-26]** 訪問間は最短の合法な有向軌道経路を採用し、長い迂回路があるだけでは拒否しません。明示した設備・辺は制約を維持。方向・図の故障・閉路・MA検査は継続します。PCCは未完成草稿の確認済み前半も実軌道に沿って表示し、未確認部分のみ推定線とします。 [Path policy](doc/SAL-ROUTE-PATHS.en.md)

**[追加／変更 · 2026-11-26]** PCC2.6.4 / SAL0.7.6 / STA2.9.2：最初の検証失敗区間を訪問番号・設備名・IDで表示。両端を強調し、診断クリックで移動します。修正後に再検証してください。右の≡をマウス・タッチでドラッグし、離した時だけ一度送信、取消時は送信しません。ハンドルにフォーカスして上下キーでも移動可能。訪問UUID・停車時間・折返し属性は保持し、保存→検証→公開は別操作です。

**[修正 · PCC2.6.4 · 2026-11-26]** 定期更新で未変更のSAL設備・路線ボタンを再生成しません。狭い画面でも列車未選択の編集欄を維持します。SALクリックを地図ドラッグから除外し、プレビューが駅選択を妨げないよう修正。一時的なカタログ障害では草稿・入力を保持し、古いデータでの書込みを無効化します。実際の競合は手動解消が必要です。PCC更新後はCtrl+F5。

## **[破壊的変更 · 2026-11-26] 共用停車点と共有配車**

STA2.9.2 / STF5.1.4 / STCS4.3.6 / SAL0.8.0 / PCC2.6.4.

stationの4行目は一意の停車点名です。設置しても路線へ自動追加しません。awakeの3行目は運行路線、4行目は始発停車点です。旧awakeは書き換えるまで無効。旧stationは一意名へ移行するため /sal station list で確認してください。depot標識と車両帰属は保持します。

新規路線はGLOBALが既定で、優先留置グループは任意です。RESTRICTEDのみ許可グループを1つ以上必要とし、旧路線は制限を保持します。PCCで共用停車点、供給方式、優先秒数、迎車上限、要求と判断を確認できます。

旧説明のstation帰属・全路線の車両基地必須・awake基地/路線記法は本節に置き換わります。 [§8](#section-8). [共有配車契約（英語）](doc/SAL-SHARED-DISPATCH.en.md) · [中国語本番テスト手順](../SkyATO-Lite/TEST.zh.md)


**[修正 · 2026-11-25]** STF5.1.2 / SAL0.7.6：前進・後退を選択してから既定のFS/MAを要求します。車体の一部がdepot標識上にあり3秒停止するとランダムな6桁コードを表示します。停止中の `/sal handover` で即時発行、`/sal handover <コード>` で確認し、`/st release` で移管します。自動入庫の中央停止は維持します。


**[破壊的変更 · 2026-11-25]** depot は列車中央を基準に停止します。予定中心は自分の留置範囲内だけで補正し、全長を収容できない場合は別位置を探します。隣接標識間は線路に沿って中分し、間隔を確保します。片端線は奥から、両端線は両方向の合法経路を評価し、他車による閉塞を除外します。PCC に容量・出入口種別・境界・目標偏差を表示します。従来の先頭基準の車両は手動で再配置してください。station は変更しません。

STA2.9.2 / STF5.1.4 / STCS4.3.6 / SAL0.8.0 / PCC2.6.4. [中文契约](doc/SAL-CENTRE-STABLING.md) · [English contract](doc/SAL-CENTRE-STABLING.en.md)


## **[2026-11-24] 追加／修正：PCC 2.4.1 地図表示**

~~選択した線路や設備にブラウザー標準のフォーカス枠を表示。~~ 実際の線路形状に沿う線、または設備の小さな円で選択を示します。線幅は画面上で一定で、地図を拡大しても巨大化しません。マウス選択とキーボードフォーカスの表示を維持します。

文字の A− / A+ の隣に **H− / H+**（50%–250%）、百分率のリセットボタン、色選択を追加しました。百分率を押すと100%に戻ります。大きさと色はこのブラウザーに保存され、保存できない場合も操作できます。

工務設備の下に **Balise（地上子）、END、ORIGIN、分岐器** を追加しました。親のチェックで全選択／全解除、子は個別に切り替えられます。一部のみ選択中は親が半選択になります。記号・名称・分岐方向矢印を一緒に非表示にし、線路の背景とSALレイヤーは独立して扱います。

表示のみの設定で、RailGraph・設備・路線・MA・占有は変更しません。旧ページの更新には Ctrl+F5 を使用してください。


## **[追加／変更 · 2026-11-24] PCC統一地図と運行路線編集**

同じRailGraphと視野で工務・SAL・運行路線・実況を個別表示。既存の転轍操作Tokenで編集モードに入り、路線を選択するか既存基地を最低1箇所指定して草稿を作成します。

depotを先に登録。応答子・分岐器・有向辺・当路線stationを選び、訪問順・停車秒・折返しを設定します。実標識は変更しません。保存・検証・公開は別操作で、既存タスクは元の公開版を保持します。

ゲーム/PCC同時編集は双方を凍結し、再起動でも解除しません。保存・検証・公開・削除を拒否し、管理者の手動解決が必要です。提案採用だけでは公開されません。ゲーム編集終了は `/sal route close <路線>`、publish成功でも会話を閉じます。

`/sal route create Line1 maintown` · `/sal route depot Line1 maintown,otherdepot` · `/sal route resolve Line1 DISCARD`

[PCC統一地図と運行路線編集](doc/PCC-ROUTE-EDITING.en.md)


[中文详细手册](README.zh.md) · [Detailed English manual](README.en.md) · [Manuel détaillé français](README.fr.md) · [Uitgebreide Nederlandse handleiding](README.nl.md) · [日本語詳細マニュアル](README.ja.md) · [Подробное руководство на русском](README.ru.md) · [文語體鐵道運轉詳細規程](README.ja.classical.md)

2026-11-24配布版です。従来の詳細Manuelを今回の最終実装に合わせて整理しました。変更のない説明は残し、追加・変更・削除・照会の変更を太字で示します。廃止した手順は取り消し線で保存します。旧マニュアルは履歴資料です。

## 先に確認する非互換変更

- STF旧station/cruise/start/stop/spawn/destroy/property自動処理と標識監視は削除され、再有効化設定はありません。旧標識とファイルは残りますが自動運転を実行しません。
- ~~`/st property demo mode auto` / `mode automatic`~~ は廃止しました。自動運行はSAL、手動運転と実体操作・工務設備はSTFが担当します。
- ~~`/st release` だけで自動移管に同意したことになる~~：庫位でSAL移管を先に確認し、同じ運転権を明示的に解放する必要があります。
- ~~既定は影方式MAでATPは介入しない~~：新しい運転セッションは既定でFSを要求し実行型保護を使います。SALも同じMA/ATP監視を受けます。有効なMA取得前は制動保持。影方式は明示的な試験用です。
- ~~`scan.only-loaded-chunks: false` で建図時にチャンクを読み込む~~：現在は読込済み領域だけを調べ、旧値をtrueへ移行します。未読込は断線や在線解消の証明ではありません。
- 5プラグインを一式で更新してください。世界、編成、RailGraph、SAL状態、実体破棄確認、全在線台帳を保存し、切り戻しは同時点の一式を復元します。

**[追加 · 2026-11-21]** 今回の成果物はSAL固定運行・出入庫、手動/自動移管、RailGraph局所更新、実行型MA/ATP表示、PCC独立運行地図です。指令はSAL青色 `[SkyATO-Lite]`、STF灰色、STCS黄色。旧既定接頭辞だけを移行し、独自設定は保持します。バージョン欄にSALを追加し、旧ATP非介入表示を修正しました。

| ファイル / 構成 | 版 | 役割 |
| --- | --- | --- |
| SkyworldTrainAPI / STA | **2.10.4** | 型付き契約、テレメトリ、運転・指令サービス |
| SkyTrainFolia / STF | **5.1.17** | 編成、物理、チャンク票、手動運転、TIMS、ATP、実体操作 |
| STCS | **4.4.6** | 工務、軌道図、測位、在線、予約、MAと進路裁定 |
| SkyATO-Lite / SAL | **0.9.9** | 運行計画、呼出、停車、乗客Title、入庫と移管。実体は直接操作しない |
| SkyPCC / PCC | **2.7.3** | 工務/運行Web地図、車両基地一覧、認証付き指令操作 |

## 目次

1. [目的・構成・今回の成果物](#section-1)
2. [導入・移行・切り戻し](#section-2)
3. [権限と言語](#section-3)
4. [最初の手動運転列車](#section-4)
5. [指令一覧](#section-5)
6. [車両諸元と属性](#section-6)
7. [線区と分岐器の建設](#section-7)
8. [SAL運行路線・標識・運転権移管](#section-8)
9. [実行型MA・既定FS・ATP](#section-9)
10. [SkyPCC工務地図と運行地図](#section-10)
11. [音響と運転台表示](#section-11)
12. [STA契約とHTTP](#section-12)
13. [永続化と障害調査](#section-13)
14. [受入試験と制限](#section-14)
15. [開発・ソース・配布](#section-15)

<a id="section-1"></a>

## 1. 目的・構成・今回の成果物

**[変更 · 2026-11-21]** SAL運行路線は順序付き停車・経路計画、STCS工務線区は所属とキロ程です。両者は別概念です。SALはRailGraphを参照し、STCSが進路とMAを裁定、STA/STF経由で実体を操作します。ゲーム内ATPであり認証済みETCSではありません。

| ファイル / 構成 | 版 | 役割 |
| --- | --- | --- |
| SkyworldTrainAPI / STA | **2.10.4** | 型付き契約、テレメトリ、運転・指令サービス |
| SkyTrainFolia / STF | **5.1.17** | 編成、物理、チャンク票、手動運転、TIMS、ATP、実体操作 |
| STCS | **4.4.6** | 工務、軌道図、測位、在線、予約、MAと進路裁定 |
| SkyATO-Lite / SAL | **0.9.9** | 運行計画、呼出、停車、乗客Title、入庫と移管。実体は直接操作しない |
| SkyPCC / PCC | **2.7.3** | 工務/運行Web地図、車両基地一覧、認証付き指令操作 |

**[追加 · 2026-11-21]** 今回の成果物はSAL固定運行・出入庫、手動/自動移管、RailGraph局所更新、実行型MA/ATP表示、PCC独立運行地図です。指令はSAL青色 `[SkyATO-Lite]`、STF灰色、STCS黄色。旧既定接頭辞だけを移行し、独自設定は保持します。バージョン欄にSALを追加し、旧ATP非介入表示を修正しました。

~~**[変更 · 2026-11-21]** `<線区>:up|down`方向優先、単線駅間全体予約、途中で複数回折り返す汎用探索、Python計算デーモンは設計段階です。現在の出入庫は停車時に両方向を評価できますが、任意配線での多段折返しを保証しません。~~

**[更新 · SAL 0.8.0]** 迎車・入庫で最大4回の換向を行う有界探索を実装済みです。上下行優先、単線駅間全体予約、無制限の汎用入換、Python計画デーモンは設計段階です。 [Details](doc/SAL-MANEUVERS-AND-HANDOVER.en.md)

[TRAFFIC-PLANNING-DAEMON-DESIGN](doc/TRAFFIC-PLANNING-DAEMON-DESIGN.md)

<a id="section-2"></a>

## 2. 導入・移行・切り戻し

**[変更 · 2026-11-21]** Java25と対応Shiroha/Folia26.2または26.3が必要です。PCCは通常ブラウザーで利用し、クライアントMOD・TrainCarts/BKCommonLibは不要です。すべてのFolia版への対応ではありません。

1. ZIPを全展開し、世界とpluginsをバックアップして停機。配布plugins/内5JARをサーバーpluginsへコピーし旧同名版を除きます。文書をpluginsへ入れないでください。
2. 一度起動して既定設定と5モジュールを確認し、停機して設定を統合、完全再起動します。ホットアンロードは使いません。
3. `/st version ja`、`/stcs status`、`/sal help` を確認。サーバー機で http://127.0.0.1:8765/ を開き、更新後は強制再読込。遠隔公開は別途プロキシ・認証を設定します。
~~4. `/st reload` は編成も再読込するため全列車停止が必要です。STCS/PCC設定は再起動。SAL旧タスクはRECOVERY_REQUIREDとなり、確認後resumeでまず入庫します。~~ **[2026-11-27]** See the conditional RESTART_CHECK policy above.
5. 更新時に台帳を消去しません。SHA256はファイル照合用です。Sourceと参照文書・画像は同梱し、切り戻しは整合したバックアップを使います。

```text
SkyworldTrainAPI-2.9.2.jar
SkyTrainFolia-5.1.4.jar
STCS-4.3.6.jar
SkyATO-Lite-0.8.0.jar
SkyPCC-2.6.4.jar
```

[SHA256](../Latest/SHA256.json) · [Component licenses](../LICENSES.md) · [ASSET-LICENSE](ASSET-LICENSE.md)

<a id="section-3"></a>

## 3. 権限と言語

**[追加 · 2026-11-21]** 未確認release、下車、切断、移動、運転士/庫位変更、期限切れでは移管しません。手動状態は保存。運転者skyatolite.driver+skytrain.use、管理skyatolite.adminが必要です。

| 権限 | 既定 | 主な用途 |
| --- | --- | --- |
| `skytrain.use` | 全員 | 基本照会、個人言語・単位、通常の運転指令 |
| `skytrain.admin` | OP | 列車編成、属性、雛形、遠隔運転、分岐器管理、保存・再読込み |
| `stcs.use` | 全員 | 近傍施設照会、図状態 |
| `stcs.ma` | 全員 | 運転士による MA 要求・解放。有効な運転権と許容状態も必要 |
| `stcs.admin` | OP | 施設登録、再構築・書出し、占有・MA 診断、防護状態、分岐器管理 |

権限は運転権ではありません。`stcs.ma` を持っていても、別の運転士に代わって MA を要求できません。防護状態の管理では、管理者自身が対象列車に着席している必要があります。位置依存の指令はすべて操作卓から実行できるわけではありません。

PCC の HTTP 制御は別個の認証票、ループバック接続および同一生成元検査を用い、Minecraft の OP 権限を継承しません。一般旅客に制御認証票を渡さないでください。

```text
/st lang jp
/st lang ja
/st lang zh
/st lang fr
/st help 2 jp
/stcs help 1 fr
/sta version ja
/skypcc help
```

`ja` と `jp` はいずれも日本語を選択します。四つの根指令はいずれも `help` と `version` に対応します。運転台表示、防護、MA 表示は STF の利用者別言語設定に従います。一部の旧管理・診断文は中国語または英語のままです。**蘭語文書があっても、ゲーム内言語に蘭語が追加されるわけではありません。**

PCC の言語選択は閲覧器に独立して保存され、ゲーム内言語には影響しません。

<a id="section-4"></a>

## 4. 最初の手動運転列車

**[変更 · 2026-11-21]** 既定FS要求は取得済みFSではありません。手動は明示運転権、SALも有効な実行型MAが必要。SB/復帰/許可なしは制動保持。

平坦で読込み済み、かつ他列車のない試験線路に数両のトロッコを置きます。隣接線の車両を編成に含めないよう、小さい探索半径を指定します。

管理者が実行：

```text
/st scan 6
/st create demo 6
/st info demo
/st property demo trainnumber T001
/st property demo mode manual
```

車内に乗り、次を実行：

```text
/st lang jp
/st drive
/st forward
/p1
/n
/b3
/b7
```

- `P1..P4` は力行段、`B1..B7` は常用制動段、`EB` は非常制動です。
- `/n` は主幹制御器の中立、`/st neutral` は逆転器の中立であり、両者は異なります。
- 逆転には低速・停止検査があります。強制逆転を通常の制動代わりにしてはいけません。
- 乗り直すたびに `/st drive` で運転権を取得します。他の運転指令が暗黙に運転権を取得することはありません。
- 降車、切断、死亡、列車変更、運転席実体の消失時は、運転権を取消し、力行を零にして非常制動を掛けます。他の旅客に自動で運転権を渡しません。
- `/st release` は明示的に運転権を解放し、非常制動を掛けます。自動運転には、さらに完全停止と明示的な `mode auto` 設定が必要です。

### 快捷欄

`/st hotbar` を有効にする前に、快捷欄の **第 5 枠**を選択してください。有効化そのものは N を入力せず、既存の制動も解除しません。その後の枠変更で段位を入力します。

| 枠 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 段位 | B7 | B5 | B3 | B1 | N | P1 | P2 | P3 | P4 |

再度 `/st hotbar` を実行して解除するときは、第 5 枠である必要はありません。`/st cab` で図形運転台を開くこともできます。どちらも先に `/st drive` が必要です。

<a id="section-5"></a>

## 5. 指令一覧

`<...>` は必須、`[...]` は任意です。以下は推奨記法であり、過去の別名を網羅するものではありません。

### 運転士・照会指令

| 指令 | 用途 |
| --- | --- |
| `/st help [page] [language]`、`/st version [language]` | 説明および導入済み版 |
| `/st list`、`/st info [train]` | 列車一覧、状態、自動標識阻止理由 |
| `/st scan [radius]` | 近傍トロッコ探索 |
| `/st drive`、`/st release` | 運転権取得・解放 |
| `/st cab`、`/st hotbar` | 運転台・快捷欄画面 |
| `/st forward`、`/st neutral`、`/st backward` | 逆転器 |
| `/st p1` から `/st p4`、`/st n`、`/st b1` から `/st b7`、`/st eb` | 主幹制御器。`/p1`、`/n`、`/b7` などの根指令も利用可能 |
| `/st horn`、`/st bell` | 警笛・電鈴 |
| `/st lang zh\|en\|fr\|jp\|ru` | 個人言語 |
| `/st speedunit kph\|mph\|block/tick` | 表示単位。別名 `/st unit`。管理指令の数値単位は変えない |
| `/st balise [info]`、`/st origin [info]`、`/st end [info]` | 近傍施設 |
| `/st mileage [train]` | 里程。列車を明示指定する場合は管理者権限が必要 |

### STF 管理者指令

| 指令 | 用途 |
| --- | --- |
| `/st connect [radius]` | 近傍トロッコの連結 |
| `/st create <name> [radius]` | 列車編成の作成 |
| `/st append <train> [radius]` | 車両追加。初期の列車制御試験では固定編成を推奨 |
| `/st unlink` | 最寄りトロッコの結付け解除 |
| `/st remove <train>` | 列車定義を削除。STCS 阻塞を消す近道ではない |
| `/st start <train> [speed]`、`/st stop <train>` | 旧来の目標速度制御・停止。MA 承認ではない |
| `/st reverse <train>` | 逆転。停止検査あり |
| `/st speed <train> <speed>`、`/st maxspeed <train> <speed>` | 目標速度・列車上限。単位は block/tick |
| `/st spacing <train> <spacing>` | 車両間隔。全体の密着編成設定による制限あり |
| `/st property <train> <key> [value]` | 値なしで照会、値ありで設定 |
| `/st tag <train> add\|remove\|list [tag]` | 標札 |
| `/st owner <train> add\|remove\|list [player]` | 所有者付帯情報 |
| `/st route <train> set\|add\|clear\|list [destination...]` | 行先一覧。完全な自動進路構成ではない |
| `/st savedtrain list` | 雛形一覧 |
| `/st savedtrain save <train> <template>` | 雛形保存 |
| `/st savedtrain spawn <template> [train]` | 利用者近傍に雛形列車を生成 |
| `/st switch list`、`/st switch scan [radius]` | 分岐器一覧・読込み済み領域探索。既定 32、最大 128 ブロック |
| `/st switch info`、`/st switch set straight\|diverging` | 8 ブロック以内の最寄り分岐器を照会・転換要求 |
| `/st switch remove`、`/st switch cleanup` | 最寄り定義削除・無効登録整理。`remove` は世界内ブロックを残す |
| `/st balise list`、`/st origin list`、`/st end list` | 施設一覧 |
| `/st clearkm <line>` | 線路里程標定を消去。占有は消さない |
| `/st admin release\|p1..p4\|b1..b7\|n\|eb <train>` | 明示的な遠隔管理運転 |
| `/st syncstatus` | 表示同期診断 |
| `/st save`、`/st reload` | 保存・再読込み。事前に全列車を停止 |

属性指令は `property <train> get <key>` および `property <train> set <key> <value>` にも対応します。本書では短い形式を用います。

### STCS

| 指令 | 権限・意味 |
| --- | --- |
| `/stcs help [page] [language]`、`/stcs version [language]` | 説明・版 |
| `/stcs inspect` | `stcs.use`。3 ブロック以内の標識 |
| `/stcs status` | `stcs.use`。図の節点・辺・改訂。列車の ATP 状態ではない |
| `/stcs ma fs` | **[変更]** 既定FS要求は取得済みFSではありません。手動は明示運転権、SALも有効な実行型MAが必要。SB/復帰/許可なしは制動保持。 |
| `/stcs ma release` | `stcs.ma` と現運転士。前方予約を解放し、車体占有は解放しない |
| `/stcs ma status` | `stcs.admin`。走行許可・阻止理由診断 |
| `/stcs admin status` | `stcs.admin`。乗車中列車の防護状態 |
| `/stcs admin isolate true\|false` | 列車制御隔離 |
| `/stcs admin bypass true\|false` | 監視迂回 |
| `/stcs admin shadow true\|false` | 影方式試験 |
| `/stcs occupancy [train-name\|uuid]` | `stcs.admin`。保持占有・車両観測 |
| `/stcs rebuild` | **[変更]** STCSが物理図を所有し、線路/設備変更は局所更新。分岐器の現開向は位相変更ではありません。rebuildは管理者周辺の読込済み源を優先し、未読込境界で停止します。 |
| `/stcs export` | `stcs.admin`。現行図を書出し。再探索ではない |
| `/stcs switch info` | `stcs.use`。8 ブロック以内の最寄り分岐器 |
| `/stcs switch change` | `stcs.admin`。近傍分岐器を転換 |

~~利用者指令は **`request` ではなく `demand`** です。内部事象名は `MA_REQUESTED` の場合があります。`/sta` と `/skypcc` は主に説明と版を示すもので、別系統の運転指令ではありません。~~

**[変更 · 2026-11-21]** `/stcs ma fs` · `/stcs ma demand` (alias)

**[照会 · 2026-11-21]** `/sal help` · `/sal status` · `/sal route list Line1` · `/sal train home`

未確認release、下車、切断、移動、運転士/庫位変更、期限切れでは移管しません。手動状態は保存。運転者skyatolite.driver+skytrain.use、管理skyatolite.adminが必要です。

<a id="section-6"></a>

## 6. 車両諸元と属性

### サーバー共通車両諸元

`plugins/SkyTrainFolia/config.yml`：

```yaml
settings:
  default-vehicle-profile: minecraft-comfort
  server-speed-limit-kmh: 420.0
```

ファイルは `plugins/SkyTrainFolia/vehicles/<id>.yml` にあります。

| ID | 参照車両 |
| --- | --- |
| `crh380b` | CRH380B |
| `cr400bf` | CR400BF |
| `keikyu-n1000` | 京急新1000形 |
| `minecraft-comfort` | ゲーム向け架空諸元 |

実車諸元は調整用の近似値であり、認証された性能資料ではありません。現行の選択は **サーバー全体で共通**です。列車別の `/st property <train> profile ...` 指令はありません。

一つの諸元は基準列車全体を表します。Minecraft 上のトロッコ両数に応じて、基準質量や性能が自動比例するわけではありません。一方、実編成長は占有、駅停止、分岐通過後に必要な収容長に影響します。

| 諸元項目 | 効果 |
| --- | --- |
| `physics-mode` | 運動模型。同梱諸元は `force` を使用 |
| `mass-tonnes` | 基準列車全体の質量 |
| `max-speed-kmh` | 車両上限。力行で到達できる保証ではない |
| `traction.acceleration-mps2.p1` から `p4` | 走行抵抗控除前の低速時総力行加速度 |
| `traction.base-speed-kmh` | 力行曲線の基底速度 |
| `traction.field-weakening-speed-kmh`、`minimum-ratio` | 高速域の力行低減・最小比率 |
| `brake.deceleration-mps2.b1` から `b7` | 常用制動の総減速度 |
| `brake.emergency-mps2` | 非常制動の寄与分 |
| `resistance.rolling-mps2` | 転がり抵抗 |
| `resistance.air-mps2-at-100-kmh` | 100 km/h 時の空気抵抗基準。速度の二乗に比例 |
| `resistance.grade-mps2` | 勾配加速度係数 |
| `control.direction-change-speed-kmh` | 逆転許容の低速閾値 |
| `automatic.*` | **[変更]** 編成、物理、チャンク票、手動運転、TIMS、ATP、実体操作 / V_target |


`drive-power-acceleration-p1` など旧来の分散項目は、現行の車両諸元編集方式ではありません。編集前に複製保存し、再読込み前に全列車を止めるか、停止中に編集して再起動してください。

### 130 km/h 制限が残る理由

車両上限、サーバー上限、列車別に保存された `maxspeed` は、いずれも速度を制限します。既定の車両諸元を変えても、既存列車の上限は消えません。

公称縮尺 1 ブロック = 1 m、20 TPS では、`km/h = block/tick × 72` です。

```text
/st property demo maxspeed
/st maxspeed demo 5
```

ここで `5` は 360 km/h を意味し、5 km/h や文字列 `5kmh` ではありません。これより低い車両・サーバー上限は引き続き適用され、力行と抵抗の釣合いで上限に届かない場合もあります。個人表示単位は指令の解釈を変えません。

### 列車識別と列車番号

```text
/st property demo name test01
/st property test01 displayname Test Train
/st property test01 trainnumber G001
/st property test01 trainnumber
/st property test01 trainnumber clear
/st property test01 mode auto
/st property test01 pushable true
```

- `name` は管理対象列車を指令中で識別します。改名後は新しい名称を使います。
- `trainnumber` は別個の列車番号です。先頭の零を保持し、最大 32 文字、制御文字と `|` は使用不可、重複は禁止されません。`clear` または `-` で消去します。
- `displayname` は表示用付帯情報で、内部 UUID ではありません。
- その他の属性：`destination`、`collision`、`playersenter`、`playersexit`、`pickupitems`、`invincible`、`allowplayertake`、`requirepoweredcart`、`sound`、`keepchunksloaded`、`gravity`、`friction`、`waitticks`、`speed`、`maxspeed`、`spacing`。
- `pushable=true` だけでは不十分です。運転士の存在、未解放の手動介入、運転状態によって押込みが阻止される場合があります。`/st info` を確認してください。
- 所有者・標札・進路の付帯情報は、完全な進路制御、運行指令、所有者別利用制限を意味しません。

<a id="section-7"></a>

## 7. 線区と分岐器の建設

**[変更 · 2026-11-21]** STCSが物理図を所有し、線路/設備変更は局所更新。分岐器の現開向は位相変更ではありません。rebuildは管理者周辺の読込済み源を優先し、未読込境界で停止します。

### 物理位相構造と線区帰属

RailGraph は節点、接続口、許容遷移、有向辺、幾何形状を保存します。線名と里程は注記であり、接続されたすべての分岐器を越えて無制限に伝播させる情報ではありません。

- `test_up`、`test_down` のような一意の線名を、対象地上子で一貫して用いてください。
- Origin/End は線区帰属を区切りますが、物理的な線路終端である必要はありません。その先の線路も物理的接続を保つべきです。
- 線名のない側線地上子は、本線名を無制限に伝播させずに側線を標示します。
- 同じ線名付き標識間に複数経路がある場合、意図する本線側分岐に線名付き地上子を追加します。分岐器の現在開通方向は恒久的な線区帰属ではありません。
- 里程不明は不明のままです。別標識に近いだけでは推定できません。

### 四行式 STCS 標識

特に複線区間では、対象線路との対応が明確な位置に標識を設置します。

起点：

```text
[STCS]
origin
test_up
right
```

本線地上子：

```text
[STCS]
balise
test_up
0010
```

終点：

```text
[STCS]
end
test_up
right
```

第 3 行を空欄にした側線地上子：

```text
[STCS]
balise

5010
```

Origin の第 4 行は線区の正方向へ、End の第 4 行は線区外方へ向け、線区内方はその反対です。相対方向は標識面に対して解釈し、PCC 画面上の左右ではありません。`signal` は節点として登録できますが、信号現示による ATP が実装済みであることを意味しません。

### STF 分岐器標識

STCS は登録済み STF 分岐器を取り込み、すべての曲線線路を取り込むわけではありません。登録は大文字小文字を区別せず `[stf]`、`[+stf]`、`[SkyTrain]`、`[+SkyTrain]` を認識します。赤石作動と施設の存在は別問題であり、`+` の追加は一般的な欠落辺修正にはなりません。

既存の正面取付配置の例：

```text
[SkyTrain]
switch
fl
S01
```

第 4 行は分岐器名で、UUID が識別子として残ります。**STF の `switch` は TC の `switcher` ではありません。**

壁面標識は既存の側面・線路下配置に対応します。正面配置 `fl/fr` では、標識の取付けブロックから二つ上に転換中心線路を置きます。天井吊下標識では、標識 → 上の支持ブロック → さらに上の転換中心線路とし、斜めではなく東西南北に揃えます。中心には通常の転換可能線路を用います。結付けた梃子は分岐器転換に追随し、隣接赤石ブロックへ通知します。複雑な回路はゲーム内で検証してください。

建設後：

```text
/st switch scan 32
/st switch list
/stcs inspect
/stcs rebuild
/stcs status
/stcs export
```

再構築は登録施設を起点とし、世界全体を無制限に探索するものではありません。WorldEdit 使用後は登録を確認してください。既定では読込み済み区画だけを探索し、探索不完全時は既存位相を保持します。未観測線路を無から再構築することはできません。

```yaml
scan:
  max-distance-meters: 256.0
  blocks-per-meter: 1.0
  marker-rail-search-radius: 3.0
  only-loaded-chunks: true
graph:
  file: railgraph.json
  pretty-print: true
```

この探索距離は MA 前方探索距離ではありません。長い区間には適切な標識または大きい探索上限が必要です。STF/STCS の距離縮尺は通常 1 ブロック毎メートルで統一してください。

<a id="section-8"></a>

## 8. SAL — 共用停車点と共有配車

**[破壊的変更 · 2026-11-26]** stationの4行目は一意の停車点名です。設置しても路線へ自動追加しません。awakeの3行目は運行路線、4行目は始発停車点です。旧awakeは書き換えるまで無効。旧stationは一意名へ移行するため /sal station list で確認してください。depot標識と車両帰属は保持します。

新規路線はGLOBALが既定で、優先留置グループは任意です。RESTRICTEDのみ許可グループを1つ以上必要とし、旧路線は制限を保持します。PCCで共用停車点、供給方式、優先秒数、迎車上限、要求と判断を確認できます。

共用station/depotを登録し、既存TokenでPCC編集へ入り、設備・方向・訪問順を指定して保存→検証→公開。GLOBALの優先群は任意、RESTRICTEDは必須です。ゲームとPCCの競合は両側を凍結し、手動解消が必要です。

| Sign | 1 | 2 | 3 | 4 |
| --- | --- | --- | --- | --- |
| Depot | [SAL] | depot | maintown | L5-1 |
| Public stop | [SAL] | station | 15 | MainStart |
| Call | [SAL] | awake | MainTour | MainStart |
| Title | [SAL] | message | Welcome | 5 |
| Cruise | [SAL] | property | v_target | 40kmh |

`[SkyATOL]` = `[SAL]`.

削除済み旧記法: ~~station: 15 / Line1 (route ownership)~~; ~~awake: maintown / Line1~~; ~~/sal awake maintown Line1~~.

Bで呼ぶとA→B→C→AをB→C→A→Bへ回転し、終了後入庫します。同一駅の複数訪問はPCCの名前@訪問UUIDを使用。末尾の始発重複は閉路別名です。実行中任務は元の公開版を保持します。

```text
/sal station list
/sal route create MainTour
/sal route direction MainTour east
/sal route bind MainTour <deviceUUID>
/sal route choose 1
/sal route list MainTour
/sal route remove MainTour 3
/sal route supply MainTour global 30 120
/sal route depot MainTour maintown
/sal route depot MainTour none
/sal route preview MainTour
/sal route validate MainTour
/sal route publish MainTour
/sal route close MainTour
/sal route resolve MainTour DISCARD
/sal route retire MainTour
/sal route delete MainTour
/sal train home maintown
/sal awake MainTour MainStart
/sal status
/sal stop <train-name>
/sal resume <train-name>
/sal finish <train-name>
```

既定500msの集約後、同じ公開版・始発訪問の迎車を優先再利用し、それ以外は待機SAL車両を最大割当・最小費用で選びます。走行可能経路、車体障害、完全で新鮮な観測、有人運転権、既存任務は必須条件です。推定迎車秒数＋非優先群加算（既定30秒）＋任意の在庫加算、迎車上限120秒。待ち時間を重み付けし120秒で理由付き失効となります。

専用JVMスレッドは不変スナップショットだけを計算します。SALは確定前に図・公開版・有効期限・車体位置/方向/編成・帰属・運転権を再照合します。MAと進路の唯一の権限はSTCS、STA経由でSTFが実体を操作します。外部Pythonデーモンは導入しません。

既存SAL待機車は再移管不要です。手動車体がdepotに重なり3秒停止すると6桁確認コードを提示。/sal handover で即時要求、/sal handover <code> で承認し運転士が /st release を実行します。単独の解放は承諾になりません。入庫待機車は /sal release 後 /st drive で手動運転できます。

~~再起動で未確定要求は取り消し、既存任務はRECOVERY_REQUIREDを保持。保存・定位・MA異常を低費用で無視しません。GLOBALは適合する任意グループへ入庫、RESTRICTEDは許可群だけです。中心停止と全車体空間判定を維持。ETAは完全な混雑・加速モデルではなく、予測再配置や任意の多段折返しも未実装です。~~ **[2026-11-27]** See the conditional RESTART_CHECK policy above.

[共有配車契約（英語）](doc/SAL-SHARED-DISPATCH.en.md) · [中国語本番テスト手順](../SkyATO-Lite/TEST.zh.md)

<a id="section-9"></a>

## 9. 実行型MA・既定FS・ATP

**[変更 · 2026-11-21]** 既定FS要求は取得済みFSではありません。手動は明示運転権、SALも有効な実行型MAが必要。SB/復帰/許可なしは制動保持。

FSは速度/EoA曲線を監視。SH/SR既定40km/h、低い曲線ならそちらを遵守。TR停車後ack→PT、release→SB、原因確認と再要求。TIMSを先に実復旧・確認します。

初回経路要求後は静かな更新でSTCSがMA延長。経路/版変更、権利喪失、期限切れでは有効な再要求が必要で、遅延心拍は旧許可を復活させません。

影方式はsimulationOnly=true/executable=falseの試験。BYPASS/ISOLATED/RECOVERINGの条件は残ります。

MA解放は車体在線を保持。未読込/切断/時間経過は出清証明ではありません。明示削除は完全破棄回証と仮想運転士の後始末で当該編成だけ出清し、他列車は保持します。

```text
/stcs ma fs
/stcs ma status
/stcs ma ack
/stcs ma release
```

### 設定と局所建図

STCSが物理図を所有し、線路/設備変更は局所更新。分岐器の現開向は位相変更ではありません。rebuildは管理者周辺の読込済み源を優先し、未読込境界で停止します。

既知接続は未読込時も保持し静的計画に利用。未観測方向は未知、既知断線は未読込でも断線のまま。在線・実体開向・MAは別に確認します。

既定60秒で読込済み軌道を再点検。1–86400秒、1–64源/バッチ。正常点検はrevisionを変えません。SALは影響依存だけ再検証しますが、MAの全体図版管理は維持します。

```yaml
graph:
  review-interval-seconds: 60
  sources-per-tick: 4
ma:
  enabled: true
  look-ahead-meters: 600.0
  lock-distance-meters: 150.0
  max-authority-distance-meters: 300.0
  check-exit-capacity: true
```

`look-ahead` ≠ `lock-distance` ≠ `max-authority-distance`

`FS lock = max(lock-distance, v²/(2a) + v×lead + buffer)`

`a = 1 m/s²; lead = 5 s; buffer = 25 m; v = m/s`

[RAILGRAPH-INCREMENTAL](doc/RAILGRAPH-INCREMENTAL.md) · [STCS-DYNAMIC-SWITCH-LOCK](doc/STCS-DYNAMIC-SWITCH-LOCK.zh.md) · [CONFIGURATION-SWITCHES](doc/CONFIGURATION-SWITCHES.md)

<a id="section-10"></a>

## 10. SkyPCC工務地図と運行地図

~~**[追加 · 2026-11-21]** 工務図は設備・里程・在線・MA・操作。地図レイヤー→運行路線は別画布/視野で応答子・分岐器・原点を隠し、SAL全路線または一線を選択します。~~

**[追加／変更]** 同じRailGraphと視野で工務・SAL・運行路線・実況を個別表示。既存の転轍操作Tokenで編集モードに入り、路線を選択するか既存基地を最低1箇所指定して草稿を作成します。

DRAFT点線、VALIDATED長破線、PUBLISHED実線。検証/公開と現在依存が有効な場合のみ該当状態。草稿の推定直結は未確認軌道と明示します。

基地選択で全登録庫位を強調。総数は無効表示の登録点も含みます。留置は新鮮/完全/TIMSなしで唯一の有効庫位上。運行中はSALタスク保持で、停車/一時停止/復旧も含みます。

その他/不明は手動・段外待機・観測欠落。空枠は空線許可ではありません。古い/利用不可データは不明として扱い、零列車や現在位置に見せません。

庫位クリックで位置、列車名で詳細。独立ズーム/移動/字号/テーマ/世界選択。PCCは中英仏日、STFは露語も対応。文語・蘭語文書はゲーム言語を増やしません。

書込はweb.control-enabledとBearer必須。web.require-https-for-control既定true、falseでも認証は必要。同梱秘密情報はありません。

```yaml
web:
  enabled: true
  bind-address: 127.0.0.1
  port: 8765
  require-https-for-control: true
```

[PCC-OPERATING-MAP](doc/PCC-OPERATING-MAP.md)

<a id="section-11"></a>

## 11. 音響と運転台表示

~~運転士専用 BossBar は MA 情報と `ATP制限速度: xx km/h` を表示します。同じ影方式制限速度を側欄の第2行に表示し、無効時は `--` になります。`settings.cab-ma-bar-range-meters` は既定 300 m で、棒の尺度だけを変更します。~~

**[変更]** 既定FS要求は取得済みFSではありません。手動は明示運転権、SALも有効な実行型MAが必要。SB/復帰/許可なしは制動保持。 FSは速度/EoA曲線を監視。SH/SR既定40km/h、低い曲線ならそちらを遵守。TR停車後ack→PT、release→SB、原因確認と再要求。TIMSを先に実復旧・確認します。

### MA 音響設定

STF 設定の `settings` 配下ではなく、**最上位**に置きます。

```yaml
ma-sounds:
  enabled: true
  granted:
    enabled: true
    sound: minecraft:block.anvil.land
    category: MASTER
    volume: 1.0
    pitch: 2.0
    count: 2
    interval-ticks: 5
```

`changed`、`released`、`shrinking`、`low` も同じ項目に対応します。既存区画へ統合し、YAML 項目を重複させないでください。

| 通知 | 既定音 | 動作 |
| --- | --- | --- |
| granted | `minecraft:block.anvil.land` | 要求した走行許可を取得。音高 2、2 回 |
| changed | `minecraft:block.anvil.land` | 大きな変化。音高 2、1 回 |
| released | `minecraft:block.iron_trapdoor.close` | 解放 |
| shrinking | `minecraft:block.note_block.bit` | 走行中に残存移動 MA が縮み始める |
| low | `minecraft:block.note_block.pling` | 残距離僅少 |

Java Edition の `namespace:path` 識別子を用い、省略時の名前空間は `minecraft` です。独自識別子には利用者側資源一式が必要です。範囲：音量 0..4、音高 0.5..2、回数 1..16、`interval-ticks` 1..200。

STCS 発動設定：

```yaml
ma:
  sound:
    enabled: true
    jump-threshold-meters: 20.0
    cooldown-ms: 1500
    low-remaining-meters: 50.0
```

零は残距離僅少閾値を無効にします。履歴幅により境界上の反復警報を防ぎます。通常の滑らかな延伸では、大変化音を繰り返すべきではありません。遅延通知は旧運転士へ鳴らし続けず、その時点の運転権を再確認します。

### 走行音と制動音

走行音量・音高は速度に応じて変化します。既定では 10 km/h 未満で無音、120 km/h で設定上限に達します。`settings.trackside-running-sound-*` を参照してください。

制動を強めたとき、または N・力行から制動へ移ったときに制動音を鳴らし、完全に制動を抜いたときに緩解音を鳴らします。段階的な制動弱めごとに緩解音は鳴りません。`settings.brake-sound-*` を参照してください。現在、主電動機音は含まれません。

`/st reload` の前に全列車を停止してください。音響だけでなくデータも再読込みします。

<a id="section-12"></a>

## 12. STA契約とHTTP

**[変更 · 2026-11-21]** STAは同一プロセスJava契約で、稼働Python/TCP RBCではありません。Message・Packet・インターフェース族を区別し、会話/順序/版/鮮度を検証します。

ATO私有Message6508、SUBSET_139 Packet1031/1032は31/32+1000への敬意。私有5115–5118は更新/庫位/移管。MAはMessage1003/Packet1015、テレメトリ1136です。

v8 OperatingNetworkServiceはschemaVersion1の読取表示、MAではありません。v9 TopologyDependencyは辺依存確認。SAL公開、PCC背景キャッシュ、HTTPは実体を読みません。JAR/DTO/URL版は独立です。

```text
GET /api/v5/graph
GET /api/v5/trains
GET /api/v5/messages
GET /api/v5/railway-events
GET /api/v5/shadow-ma
GET /api/v5/config
GET /api/v5/events
GET /api/v6/operational-ma
GET /api/v7/station-areas
GET /api/v8/operating-network
POST /api/v5/switch
POST /api/v6/sr
POST /api/v6/ma/revoke
```

[STA-V8-ATO-PROTOCOL](doc/STA-V8-ATO-PROTOCOL.md) · [STA-V5-MIGRATION](doc/STA-V5-MIGRATION.md)

<a id="section-13"></a>

## 13. 永続化と障害調査

**[変更 · 2026-11-21]** SAL state.jsonは標識・路線・home・手動待機・タスクと.bakを保存。未完了移管確認は再起動に持ち越しません。保存失敗で発車停止。occupancy-ledger.jsonとshadow-occupancy.jsonは別台帳、confirmed-destructions.jsonも保存します。

サーバーディレクトリからの相対経路：

| 経路 | データ |
| --- | --- |
| `plugins/SkyTrainFolia/config.yml`、`plugins/SkyTrainFolia/vehicles/` | 全体・音響・車両諸元設定 |
| `plugins/SkyTrainFolia/trains.yml` | 列車編成、属性、防護状態 |
| `plugins/SkyTrainFolia/savedtrains.yml` | 雛形 |
| `plugins/SkyTrainFolia/switches.yml` | 分岐器登録 |
| `plugins/SkyTrainFolia/infrastructure.yml` | STF 施設・標定 |
| `plugins/SkyTrainFolia/stations.yml`、`plugins/SkyTrainFolia/automatic-signs.yml` | 駅・標識記録 |
| `plugins/STCS/markers.yml` | STCS 標識登録 |
| `plugins/STCS/railgraph.json` | 図状態写し。占有台帳ではない |
| `plugins/STCS/occupancy-ledger.json` | 保持根拠。MA 割当強制のために削除してはならない |
| `plugins/SkyPCC/config.yml` | ウェブ設定・秘密認証情報 |

図は依然として一つの論理図・JSON 書出しで、線区別一ファイルに分割された本番用記憶装置ではありません。線名を理由に線区間の物理接続を切断しないでください。稼働中の図・台帳を直接編集せず、書出し複製を解析してください。

| 症状 | 最初の確認項目 |
| --- | --- |
| auto 表示だが駅動作なし | 運転士、明示解放、防護状態、赤石、標識列との対応、阻止理由 |
| 要求受理だが運転台に走行許可なし | `/stcs ma status` と PCC 理由。受理は割当ではない |
| SWITCH_UNKNOWN | 実体分岐器検証、読込み済み所有領域、登録、位置。図にあるだけでは不足 |
| FLEET_UNCERTAIN / 位置不明保持列車 | 台帳・UUID。配線図に列車がなくても根拠は消えない |
| NO_EXIT_CAPACITY | 全編成の進出側収容長、MA 上限、欠落・誤経路 |
| 並行進路が相互阻止 | 実経路、空間区間、旧保持資源、全編成の新鮮な観測 |
| 里程欠落・誤り | Origin/End 方向、線名付き地上子、側線境界、経路曖昧性。読込み後に再構築 |
| PCC INVALID_REQUEST | 形式・改訂・予期状態・位置・フロントエンドとバックエンドの版。必ずしも認証票ではない |
| PCC 書込み無効 | 有効設定、認証票長、ループバック、生成元、依存関係、正確な拒否理由 |
| PENDING が継続 | 非同期読込み、実体再検証・記録。成功ではない |
| 高速トロッコ不具合 | サーバー適合、領域間移動、他の実体制御・削除。速度上限だけではない |

読込み解除は列車後部の進出完了を意味せず、復元根拠は新鮮な位置ではありません。台帳品質の RECOVERING も車上防護状態 RECOVERING とは別です。

報告には、全拡張機能・サーバー版、時刻、列車名・UUID、設備識別子、再現手順、記録、書出し図、占有診断を含めてください。設定を共有する前に認証票を除去します。

- 呼出不可：公開、awake立上り、名前、手動待機、TIMS、観測、タスク。逆向きだけで手動転向を要求しません。
- 未接続：RailGraph/routingIssues、読込済み局所再走査。chunk_not_loadedだけで断線としません。
- 入庫保持：庫位、全列空間、経路、実体分岐確認、MA原因。台帳を消去しません。
- 削除後在線：UUID、完全回証、仮想運転士を確認。不明実体は安全削除ではありません。
- 運行表示不可：SAL/STA版・サービス、図版・鮮度、ブラウザー強制再読込。

<a id="section-14"></a>

## 14. 受入試験と制限

**[変更 · 2026-11-21]** 26.2/26.3で独立Java回帰。新版本文・ATP説明・SAL提示も検査し、配布内に結果を記録します。

既実施：26.3空車一運行、26.2実PCCの公開line1とmaintown2庫位。ブラウザー線型/選択/一覧/期限、363四言語キー検査済み。全配線/多列車の受入ではありません。

実線で逆向呼出、出入庫分岐、初駅再利用、L1/L2競合、全列清岔/折返、空服読込、Title、TIMS/切断/再起動、二段移管と対象車限定削除を検証してください。

[VALIDATION](../VALIDATION.md)

<a id="section-15"></a>

## 15. 開発・ソース・配布

**[変更 · 2026-11-21]** Sourceには5モジュール、共有コード、既定資源、試験を収録。展開後Common/build.ps1へJavaHomeと準備済み2試験サーバーを指定。両検証後のみLatestを公開。Minecraft本体、世界、私設設定、トークン、証明書は含みません。

```powershell
./Common/build.ps1 -ServerRoot <server26.2> -ServerRoot26_3 <server26.3> -JavaHome <jdk25>
node SkyPCC/tests/edge-line.cjs
node SkyPCC/tests/i18n.cjs
node SkyPCC/tests/operating-map-browser.cjs
./Common/package-source.ps1
```

コード/文書MITと別画像許諾を同梱。指令表示変更はMA判断、物理操作、スレッド所有境界を変えません。

[Component licenses](../LICENSES.md) · [ASSET-LICENSE](ASSET-LICENSE.md) · [TrainCarts](https://github.com/bergerhealer/TrainCarts) · [BKCommonLib](https://github.com/bergerhealer/BKCommonLib)

## 旧マニュアルと廃止手順

**[削除 · 2026-11-21]** 以下は廃止STF手順の原文です。取り消し線付きの操作は実行しないでください。

~~station/spawn/destroy 画面は TC に着想を得た慣例に従います。線路との対応付けは、任意の近傍球ではなく、線路下の標識列および取付け関係に基づきます。**これらの形式への対応は、TC の全式、遠隔標識、拡張との完全互換を意味しません。**~~

~~手動運転中の列車を station/destroy が自動介入することはありません。列車を止め、運転士が `/st release` を実行してから、明示的に `/st property <train> mode auto` を設定します。ISOLATED、RECOVERING、未解放の手動介入も自動処理を阻止します。~~

~~一般的な先頭行：`[stf]` は赤石作動、`[+stf]` は常時有効、`[!stf]` は反転、`[-stf]` は無効です。解析器は立上り・立下り縁形式にも対応しますが、実際の発動は動作種別によります。~~

**駅**


~~`[+stf]`~~
~~`station`~~
~~`5`~~
~~`continue 40kmh`~~


~~| 行 | 意味 |~~
~~| --- | --- |~~
~~| 1 | 先頭行・作動条件 |~~
~~| 2 | station。対応する発進距離・時間・加速度、停止位置補正を任意指定可 |~~
~~| 3 | 停車時分。単独数値は秒。`5s`、`100t`、`00:05` 形式にも対応 |~~
~~| 4 | 方向・速度。例：`continue 40kmh`、`reverse 0.4`。単位なしは block/tick |~~

~~自動列車は線区名、balise、STCS の線区設定なしでも、実際の線路をたどって前方の Station 標識を検出できます。分岐器の開通方向に従い、チャンクを強制ロードしません。前方列車の在線検知ではなく、ATP や衝突防護でもありません。~~

~~停止基準は進行方向の先頭車の中心に標識の停止位置補正を加えた位置です。編成長の半分は加算しません。2.1.3 では残距離に基づいて制動段を調整し、曲線より低速なら惰行します。実際に手前で停止した場合のみ、ヒステリシス付き低速位置合わせを行います。停車中と HOLD は B7 を維持し、手動運転は変更しません。~~

~~STF の既存 `settings` に `station-local-look-ahead-blocks: 256.0` を追加してください。範囲は 0–1024 ブロックで、0 はローカル検索を無効化します。検索は最大 200 ms ごとで、ロード済みかつ現在の Folia スレッドが管理する線路だけを参照します。設定値は探索上限であり、制動距離の保証ではありません。任意の STA/STCS グラフ照会には別設定の `station-look-ahead-blocks`（既定 8192）を使用します。十分なロード済み線路で低速から試験してください。~~

**V_target 属性標識（2.1.2 以降）**

~~この標識は自動列車の目標速度を変更します。最高速度や運転モードは変更せず、手動列車は無視します。属性標識で許可する項目は現在 `V_target` のみで、他の属性には管理者コマンドを使用します。~~


~~`[+stf]`~~
~~`property`~~
~~`V_target`~~
~~`60km/h`~~


~~単位なしはブロック/tick です。`0.4`、`8m/s`、`28.8km/h` は 20 tick/s、1 ブロック = 1 m として等価です。属性は保存され、列車と車両諸元の最高速度に従います。設定だけで停車列車を発車させません。Station の明示的な発車速度が優先され、省略時は V_target、さらに `settings.station-launch-speed`（既定 0.4）を使用します。`[+stf]` は常時有効、`[stf]` はレッドストーン制御です。管理者は `/st property demo V_target 60km/h` で設定し、`/st property demo get V_target` で確認できます。~~

**列車生成と撤去**


~~`[stf]`~~
~~`spawn 0.0`~~
~~`mmm`~~



~~制御された赤石入力で通常トロッコ三両を生成します。第 2 行は `spawn [velocity] [interval]` を受け付け、間隔は `00:30` などで指定します。第 3・4 行は連結して生成形式になります。基本車種記号は `m` 普通、`s` 箱付き、`p` 動力、`h` 漏斗、`t` TNT で、対応する雛形形式も使えます。初期試験では TNT を用いないでください。~~

~~自動生成用雛形は、明示的に auto 状態で保存する必要があります。無防護線路へ列車を連続生成しないでください。~~


~~`[+stf]`~~
~~`destroy`~~




~~destroy は実体を本当に削除します。複製保存済みの別線で試験し、手動運転列車を削除しないことを確認してください。まず駅処理を検証し、その後 spawn/destroy を別々に試験します。~~

[旧マニュアル全文（履歴用・現行手順ではありません）](doc/manual-baseline-20261120/README.ja.md)

## 操作の補足 · SAL 0.8.0 / STF 5.1.4

手動で車体の一部を depot に重ねて3秒停車するか、/sal handover でコードを取得します。30秒以内に /sal handover CODE で確認し、/st release を明示します。単なる解放は同意になりません。未送達通知は再試行、期限切れは新コードに更新します。迎車・入庫は整列の空間を確かめ最大4回換向できます。短い・占有された線路や保護保持を無視しません。再起動後は管理者の復旧確認を待ちます。チャンク待機中は手柄を保持して実牽引を禁止し、新しい中立・制動入力を優先します。
