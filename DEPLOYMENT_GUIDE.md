# 🚀 HƯỚNG DẪN DEPLOY CLOUD FUNCTIONS

## ✅ Đã hoàn thành:

1. ✅ Đã cài đặt npm dependencies trong thư mục `functions/`
2. ✅ Đã tạo `firebase.json` và `.firebaserc`
3. ✅ Đã thêm Firebase Messaging dependency vào `app/build.gradle`

## 📋 Các bước tiếp theo:

### Bước 1: Login vào Firebase (chỉ cần làm 1 lần)

```powershell
firebase login
```

### Bước 2: Deploy Firestore Rules

```powershell
firebase deploy --only firestore:rules
```

### Bước 3: Deploy Cloud Functions

```powershell
firebase deploy --only functions
```

**Lưu ý:** Deploy lần đầu có thể mất 5-10 phút.

### Bước 4: Kiểm tra Functions đã deploy

```powershell
# Xem danh sách functions
firebase functions:list

# Xem logs
firebase functions:log
```

## 🔍 Kiểm tra Functions trên Firebase Console

1. Mở https://console.firebase.google.com/
2. Chọn project: **locketclone-f84b2**
3. Vào **Functions** tab
4. Kiểm tra các functions sau đã được deploy:
   - ✅ processNotification
   - ✅ onNewPost
   - ✅ onNewReaction
   - ✅ onFriendRequest
   - ✅ onNewMessage
   - ✅ sendDailyReminders
   - ✅ cleanupOldNotifications

## 🧪 Test Cloud Functions

### Test 1: Tạo notification thủ công trong Firestore

1. Mở Firestore Console
2. Tạo document mới trong collection `notifications`:

```json
{
  "type": "new_content",
  "targetUserId": "YOUR_USER_ID",
  "title": "Test Notification",
  "body": "This is a test",
  "priority": "high",
  "status": "pending",
  "timestamp": [SERVER_TIMESTAMP]
}
```

3. Kiểm tra logs:

```powershell
firebase functions:log --only processNotification
```

### Test 2: Tạo post mới (trigger automatic notification)

1. Trong app, tạo một post mới
2. Xem logs để kiểm tra function `onNewPost` đã chạy:

```powershell
firebase functions:log --only onNewPost
```

## ⚡ Quick Commands

```powershell
# Deploy tất cả
firebase deploy

# Deploy chỉ functions
firebase deploy --only functions

# Deploy 1 function cụ thể
firebase deploy --only functions:processNotification

# Xem logs realtime
firebase functions:log --only functions

# Delete một function
firebase functions:delete FUNCTION_NAME
```

## 🐛 Troubleshooting

### Lỗi: "Firebase CLI is not installed"

```powershell
npm install -g firebase-tools
```

### Lỗi: "Billing account required"

- Cloud Functions yêu cầu Blaze Plan (Pay as you go)
- Upgrade tại: https://console.firebase.google.com/project/locketclone-f84b2/usage/details

### Lỗi: "Functions deployment failed"

```powershell
# Xem chi tiết lỗi
firebase functions:log

# Re-deploy
firebase deploy --only functions --force
```

## 📱 Sync Gradle sau khi thêm dependencies

1. Mở Android Studio
2. Click **Sync Now** ở banner phía trên
3. Đợi Gradle sync xong
4. Build project: **Build → Rebuild Project**

## ✅ Checklist hoàn thành

- [x] npm install thành công
- [x] Firebase config files đã tạo (.firebaserc, firebase.json)
- [x] Dependencies đã thêm vào build.gradle
- [ ] Firebase login (chạy `firebase login`)
- [ ] Deploy Firestore rules (chạy `firebase deploy --only firestore:rules`)
- [ ] Deploy Cloud Functions (chạy `firebase deploy --only functions`)
- [ ] Sync Gradle trong Android Studio
- [ ] Test notification trên thiết bị thật

---

**Project ID:** locketclone-f84b2

**Functions được deploy:**

1. processNotification - Xử lý notifications từ Firestore
2. onNewPost - Tự động trigger khi có post mới
3. onNewReaction - Trigger khi có reaction mới
4. onFriendRequest - Trigger khi có friend request
5. onNewMessage - Trigger khi có tin nhắn mới
6. sendDailyReminders - Scheduled function (6 PM UTC hàng ngày)
7. cleanupOldNotifications - Scheduled function (12 AM UTC hàng ngày)
