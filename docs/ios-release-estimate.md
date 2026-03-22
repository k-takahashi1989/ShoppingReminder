# iOS リリース工数見積もり

## アプリ概要

**Yorimichi（より道）** - 位置情報ベースの買い物リマインダーアプリ
技術スタック: React Native 0.84.0 / TypeScript / Zustand / MMKV

---

## 現状分析

### ✅ 既に対応済み（iOS側で存在するもの）

| 項目 | 状態 |
|------|------|
| `ios/` ディレクトリ・Xcode プロジェクト | 自動生成済み |
| `Info.plist` 位置情報パーミッション記述 | 設定済み |
| Podfile | 基本設定済み |
| React Native のクロスプラットフォームコード | ほぼ共通利用可能 |
| Notifee（通知ライブラリ） | iOS 対応ライブラリ |

### ❌ 未対応・要修正

| 項目 | 重大度 |
|------|--------|
| バックグラウンドジオフェンス（iOS 対応不可の実装） | 🔴 Critical |
| 通知サービスの iOS 設定追加 | 🟡 Medium |
| AdMob iOS 設定 | 🟡 Medium |
| Info.plist への Background Modes 追加 | 🟡 Medium |
| Maps API キー（iOS 用） | 🟡 Medium |
| Xcode 署名・証明書設定 | 🔴 必須 |
| App Store 申請準備 | 🔴 必須 |

---

## 工数詳細

### 1. バックグラウンドジオフェンスの iOS 対応（最大の課題）

**問題点:**
現在の実装は `react-native-background-actions` を使用し、バックグラウンドで10秒ごとにポーリングする無限ループ方式。

```typescript
// geofenceService.ts - このアプローチは iOS では動作しない
while (BackgroundService.isRunning()) {
  const pos = await getCurrentPosition();
  await checkGeofences(pos.latitude, pos.longitude);
  await sleep(POLL_INTERVAL_MS); // 10秒待機
}
```

**iOS の制約:**
- iOS はバックグラウンドタスクを最大30秒で強制終了する
- 無限ループによるポーリングはバックグラウンドでは機能しない
- Foreground Service（Android）に相当する仕組みが iOS に存在しない

**対応方法（2択）:**

**Option A: react-native-background-geolocation ライブラリへ移行**（推奨）
- Android と iOS の両方を統一的に扱える商用ライブラリ
- iOS の CLLocationManager ネイティブジオフェンスを内部で使用
- 既存コードの大幅リファクタリングが必要
- ライセンス費用: 無料（OSS版）〜有料

**Option B: iOS ネイティブジオフェンスを直接実装**
- iOS CLLocationManager の `startMonitoring(for:)` を使用
- アプリが終了しても OS がジオフェンスを管理
- 同時監視リージョン上限 = 20件（現在3件/メモなので問題なし）
- カスタム Native Module の実装が必要

| 項目 | 工数 |
|------|------|
| Option A: ライブラリ移行 + テスト | 3〜4日 |
| Option B: ネイティブモジュール実装 | 4〜6日 |

**→ 推定工数: 3〜6日**

---

### 2. 通知サービスの iOS 対応

**問題点:**
`notificationService.ts` の `showArrivalNotification` が Android ブロック専用になっている。

```typescript
// android: { ... } ブロックのみ存在。iOS 向け設定が未追加
await notifee.displayNotification({
  android: {
    channelId: CHANNEL_ID,
    smallIcon: 'ic_notification',  // iOS には不要（エラーにはならないが）
    ...
  },
  // ios: { ... } が未設定
});
```

**対応内容:**
- `notifee.displayNotification` に `ios` ブロックを追加
- iOS パーミッション要求フローの実装（`notifee.requestPermission()`）
- `createNotificationChannel()` は Android のみで OK（notifee が自動処理）
- iOS シミュレーター・実機での通知動作確認

**→ 推定工数: 0.5〜1日**

---

### 3. AdMob iOS 対応

**現状:**
`AdBanner.tsx` は `Platform.OS !== 'android'` で iOS では `null` を返す。
`useInterstitialAd.ts` はプラットフォームチェックなしで全環境でロードを試みている。

**対応内容:**
- iOS 用 AdMob アプリ ID を取得し `Info.plist` に `GADApplicationIdentifier` を追加
- AdBanner を iOS でも表示するか決定（または `null` のまま継続）
- `useInterstitialAd` の iOS 動作確認
- `.env` に `ADMOB_BANNER_ID_IOS` / `ADMOB_INTERSTITIAL_ID_IOS` を追加

**→ 推定工数: 0.5〜1日**

---

### 4. Info.plist・Xcode プロジェクト設定

**追加が必要な Info.plist キー:**

```xml
<!-- バックグラウンド位置情報 -->
<key>UIBackgroundModes</key>
<array>
  <string>location</string>
  <string>fetch</string>
</array>

<!-- AdMob（iOS使用時）-->
<key>GADApplicationIdentifier</key>
<string>ca-app-pub-XXXXXXXXXXXXXXXX~XXXXXXXXXX</string>

<!-- カスタム URI スキーム (yorimichi://open) -->
<key>CFBundleURLTypes</key>
<array>
  <dict>
    <key>CFBundleURLSchemes</key>
    <array><string>yorimichi</string></array>
  </dict>
</array>
```

**Xcode Capabilities（追加が必要）:**
- Background Modes → Location updates ✓
- Push Notifications ✓
- （AdMob 使用時）NSUserTrackingUsageDescription

**→ 推定工数: 0.5〜1日**

---

### 5. Google Maps iOS 対応

**現状:**
`react-native-maps` は iOS で Apple Maps（デフォルト）または Google Maps を使用できる。
現在 AppDelegate.mm に Google Maps API キーの登録がない。

**対応内容（2択）:**

| 選択肢 | 工数 | 備考 |
|--------|------|------|
| Apple Maps をそのまま使用 | 0.1日 | API キー不要、iOS ネイティブ |
| Google Maps に統一 | 0.5日 | AppDelegate.mm に API キー追加、Android と統一感あり |

**→ 推定工数: 0.1〜0.5日**

---

### 6. Xcode 署名・証明書設定

**Apple Developer Program** への登録が必要（年間 $99 / 約15,000円）。

**対応内容:**
- Bundle Identifier の決定・登録
- Provisioning Profile（App Store Distribution）作成
- Code Signing 設定
- TestFlight 用 Ad Hoc / Development 証明書

**→ 推定工数: 0.5〜1日**（アカウント取得除く）

---

### 7. iOS 実機テスト・バグ修正

**テスト内容:**
- 位置情報パーミッション要求フロー（"When In Use" → "Always"）
- バックグラウンドジオフェンス動作（アプリ閉じた状態）
- 通知タップ時のナビゲーション
- 地図表示・場所検索
- UI/UX の iOS デザインパターン準拠
- ダークモード
- iOS 16〜18 での動作確認
- iPhone SE（小画面）〜 iPhone 16 Pro Max（大画面）

**→ 推定工数: 2〜3日**

---

### 8. App Store 申請準備

| 作業 | 工数 |
|------|------|
| プライバシーポリシー作成（位置情報利用のため必須） | 0.5日 |
| App Store Connect 設定（メタデータ、カテゴリ等） | 0.5日 |
| スクリーンショット撮影・編集（複数サイズ） | 0.5〜1日 |
| TestFlight ベータテスト | 1〜2日 |
| App Review 対応（審査結果次第で修正） | 1〜3日 |

**→ 推定工数: 3.5〜7日**

---

## 工数サマリー

| カテゴリ | 最小 | 最大 |
|---------|------|------|
| 1. バックグラウンドジオフェンス iOS 対応 | 3日 | 6日 |
| 2. 通知サービス iOS 対応 | 0.5日 | 1日 |
| 3. AdMob iOS 対応 | 0.5日 | 1日 |
| 4. Info.plist・Xcode 設定 | 0.5日 | 1日 |
| 5. Google Maps iOS 対応 | 0.1日 | 0.5日 |
| 6. 署名・証明書設定 | 0.5日 | 1日 |
| 7. iOS 実機テスト・バグ修正 | 2日 | 3日 |
| 8. App Store 申請準備 | 3.5日 | 7日 |
| **合計** | **10.6日** | **20.5日** |

---

## 現実的な見積もり

| シナリオ | 工数 | 説明 |
|---------|------|------|
| **楽観** | **約2週間** | 実装がスムーズに進み、App Review 一発通過 |
| **現実的** | **約3週間** | バックグラウンド実装で想定外の問題、App Review 1回差し戻し |
| **保守的** | **約4〜5週間** | ジオフェンスの大幅リファクタリング、Apple 審査で複数回差し戻し |

---

## リスク・注意事項

### 🔴 高リスク

1. **バックグラウンドジオフェンスの iOS 実装**
   現在の polling 方式は iOS で機能しない。iOS ネイティブのジオフェンス（CLRegion monitoring）に切り替える必要があり、これがリリースの最大のボトルネック。

2. **Apple 審査（常時位置情報）**
   「常に位置情報にアクセス」を要求するアプリは Apple の審査が厳しい。
   - 利用目的を明確に説明するスクリーンショット・説明文が必要
   - 審査チームから実際にジオフェンスが機能することのデモを求められることがある

### 🟡 中リスク

3. **react-native-background-actions の iOS 挙動**
   このライブラリの iOS 実装は Android と大きく異なり、想定通りに動作しない可能性がある。

4. **Google Places Autocomplete の iOS 対応**
   `react-native-google-places-autocomplete` は iOS でも動作するが、Maps API キーの設定が必要。

### 🟢 低リスク

5. **UI の細かい調整**
   SafeAreaView、ステータスバー、ナビゲーションバーのスタイルは iOS と Android で若干異なる。

---

## 推奨アクション順序

```
Week 1:
  Day 1-2:  Xcode 署名設定 + Info.plist 修正 + ビルド確認
  Day 3-5:  バックグラウンドジオフェンスの iOS 対応（調査・設計・実装）

Week 2:
  Day 1-2:  バックグラウンドジオフェンスの実装完了・実機テスト
  Day 3:    通知 iOS 対応 + AdMob iOS 設定
  Day 4-5:  総合テスト（実機 iOS デバイス複数機種）

Week 3:
  Day 1:    App Store Connect 設定・プライバシーポリシー
  Day 2:    スクリーンショット・メタデータ準備
  Day 3:    TestFlight 提出
  Day 4-5:  App Review 待機・差し戻し対応（バッファ）
```

---

## 前提条件

- macOS 搭載の開発機（iOS ビルドは Mac 必須）
- Xcode 最新版
- Apple Developer Program 登録済み
- iOS 実機デバイス（バックグラウンド位置情報テストはシミュレーター不可）
- 担当者は React Native iOS ビルド経験がある（未経験の場合 +3〜5日）
