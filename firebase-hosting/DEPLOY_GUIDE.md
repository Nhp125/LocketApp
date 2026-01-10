# Hướng dẫn Deploy Firebase Hosting

## Bước 1: Cài đặt Firebase CLI

Mở Command Prompt hoặc PowerShell và chạy:

```bash
npm install -g firebase-tools
```

## Bước 2: Đăng nhập Firebase

```bash
firebase login
```

Trình duyệt sẽ mở để bạn đăng nhập tài khoản Google.

## Bước 3: Deploy lên Firebase Hosting

Mở terminal tại thư mục `firebase-hosting`:

```bash
cd c:\Users\Hoa\AndroidStudioProjects\android10-1\LocketBaseApp\firebase-hosting
firebase deploy --only hosting --project locketclone-f84b2
```

## Bước 4: Kiểm tra

Sau khi deploy xong, truy cập:
- https://locketclone-f84b2.web.app/add-friend/TEST123

Bạn sẽ thấy trang landing page với nút "Mở ứng dụng Locket".

## Cách hoạt động:

1. User nhận link qua Zalo: `https://locketclone-f84b2.web.app/add-friend/ABC123`
2. User bấm vào link → Mở trang web đẹp
3. Trang web tự động thử mở app bằng deep link
4. Nếu app đã cài → Mở app và điều hướng đến thêm bạn
5. Nếu chưa cài → Hiện nút tải app

## Lưu ý:

- Link **BẤM ĐƯỢC** trong Zalo/Messenger vì là HTTPS
- Trang web sẽ tự redirect mở app
- Firebase Hosting **MIỄN PHÍ**
