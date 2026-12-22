# Android Settings navigation

The guidance button opens the first available page from a fixed list of public Android Settings actions. The app resolves exported system activities and uses the page it actually resolved for the button label. If opening a page fails, the chat offers the next available destination and the manual path. Android Back returns to the same guidance question, where the user can choose **Được rồi** or **Chưa được**.

## Stage 3 route matrix

Verified on `HoiCaiNay_Test`, a Google Play Android 15 image (API 35). The app-level test started the resolved system activity for each action and pressed Back. The chat test opened Display from the text-size reply and verified the same instruction and question after returning.

| Guidance topic | Public action | Page reached on Android 15 | Fallback |
| --- | --- | --- | --- |
| Wi-Fi | `ACTION_WIFI_SETTINGS` | Wi-Fi settings entry (`WifiSettingsActivity`) | Network &amp; internet, then general Settings |
| Bluetooth | `ACTION_BLUETOOTH_SETTINGS` | Connected devices (`ConnectedDeviceDashboardActivity`). Pairing is a further tap. | Wireless settings, then general Settings |
| Text size | `ACTION_DISPLAY_SETTINGS` | Display (`DisplaySettingsActivity`), the parent of the text-size controls | General Settings, search for Cỡ chữ |
| Sound | `ACTION_SOUND_SETTINGS` | Sound (`SoundSettingsActivity`) | General Settings |
| Storage | `ACTION_INTERNAL_STORAGE_SETTINGS` | Storage (`StorageDashboardActivity`) | General Settings |
| Notifications | `ACTION_ALL_APPS_NOTIFICATION_SETTINGS` | App notification list (`NotificationAppListActivity`). The user chooses the app. | Apps settings, then general Settings |
| Mobile data | `ACTION_WIRELESS_SETTINGS` | Network &amp; internet (`NetworkDashboardActivity`). The user chooses their SIM. | General Settings, search for SIM or Dữ liệu di động |
| Location | `ACTION_LOCATION_SOURCE_SETTINGS` | Location (`LocationSettingsActivity`) | General Settings |
| Language | `ACTION_LOCALE_SETTINGS` | System languages (`LocalePickerActivity`) | General Settings |
| Accessibility | `ACTION_ACCESSIBILITY_SETTINGS` | Accessibility (`AccessibilitySettingsActivity`) | General Settings |

The emulator also opened the Apps fallback with `ACTION_APPLICATION_SETTINGS` (`ManageApplicationsActivity`) and the Settings home with `ACTION_SETTINGS` (`SettingsHomepageActivity`). On this emulator the wireless fallback opens Network &amp; internet, so the Bluetooth manual instructions point users to Connected devices or Settings search.

On Android 10–12L, the notifications route starts with Apps settings because the app notification listing action was added in Android 13. The user chooses the relevant app from Android Settings. Device manufacturers may use different labels or organize the settings further down a menu. The API 29–32 notification fallback order was covered by a unit test. Device tests used the API 35 emulator. When Android provides no matching system activity, the chat shows a manual path. [Android Settings API reference](https://developer.android.com/reference/android/provider/Settings)

## Emulator checkpoint

1. Open Hỏi cái này and tap **Cỡ chữ** in the chat suggestions.
2. Tap **Mở cài đặt Màn hình**. On the Android Settings page, find the text size control if you want to try it.
3. Press Android Back to return to the chat. Confirm that the instruction and **Bạn đã đọc chữ dễ hơn chưa?** are still present.
4. Choose **Chưa được** to get a follow-up, or **Được rồi** to finish. The answer determines the outcome.

The four starter shortcuts cover Wi-Fi, sound, text size, and storage. From the composer, you can also ask about Bluetooth, notifications, mobile data, location, language, or accessibility. For example, send `Tôi không nhận được thông báo.` or `Không ghép nối được tai nghe Bluetooth.`
