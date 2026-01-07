/**
 * Firebase Cloud Functions for Locket Push Notifications
 *
 * These functions watch Firestore events and send FCM notifications
 * to the appropriate users. Deploy these to Firebase Functions.
 *
 * Setup:
 * 1. Install Firebase CLI: npm install -g firebase-tools
 * 2. Initialize functions: firebase init functions
 * 3. Install dependencies: cd functions && npm install
 * 4. Deploy: firebase deploy --only functions
 *
 * Dependencies (package.json):
 * {
 *   "dependencies": {
 *     "firebase-admin": "^11.0.0",
 *     "firebase-functions": "^4.0.0"
 *   }
 * }
 */

const functions = require("firebase-functions");
const admin = require("firebase-admin");

admin.initializeApp();

const db = admin.firestore();
const messaging = admin.messaging();

/**
 * Process pending notifications from the notifications collection.
 * Triggered when a new notification document is created.
 */
exports.processNotification = functions.firestore
  .document("notifications/{notificationId}")
  .onCreate(async (snap, context) => {
    const notification = snap.data();
    const notificationId = context.params.notificationId;

    console.log("Processing notification:", notificationId, notification);

    try {
      // Check if notification should be sent to a topic
      if (notification.topic) {
        await sendToTopic(notification);
      } else if (notification.targetUserId) {
        await sendToUser(notification);
      } else {
        console.error("Notification has no target:", notificationId);
        await updateNotificationStatus(
          notificationId,
          "failed",
          "No target specified"
        );
        return;
      }

      // Mark as sent
      await updateNotificationStatus(notificationId, "sent");
      console.log("Notification sent successfully:", notificationId);
    } catch (error) {
      console.error("Error sending notification:", error);
      await updateNotificationStatus(notificationId, "failed", error.message);
    }
  });

/**
 * Send notification to a specific user's devices.
 */
async function sendToUser(notification) {
  const userId = notification.targetUserId;

  // Get user's FCM tokens
  const tokensSnapshot = await db
    .collection("users")
    .doc(userId)
    .collection("fcmTokens")
    .where("isActive", "==", true)
    .get();

  if (tokensSnapshot.empty) {
    console.log("No active tokens for user:", userId);
    return;
  }

  const tokens = [];
  tokensSnapshot.forEach((doc) => {
    const token = doc.data().token;
    if (token) tokens.push(token);
  });

  if (tokens.length === 0) {
    console.log("No valid tokens for user:", userId);
    return;
  }

  // Build FCM message
  const message = buildFcmMessage(notification, tokens);

  // Send multicast message
  const response = await messaging.sendEachForMulticast(message);

  console.log(`Sent ${response.successCount} of ${tokens.length} messages`);

  // Handle failed tokens (might be expired)
  if (response.failureCount > 0) {
    const failedTokens = [];
    response.responses.forEach((resp, idx) => {
      if (!resp.success) {
        failedTokens.push(tokens[idx]);
        console.error("Failed to send to token:", resp.error);
      }
    });

    // Optionally mark failed tokens as inactive
    // await deactivateTokens(userId, failedTokens);
  }
}

/**
 * Send notification to a topic.
 */
async function sendToTopic(notification) {
  const topic = notification.topic;

  const message = {
    topic: topic,
    data: buildDataPayload(notification),
    android: {
      priority: notification.priority === "high" ? "high" : "normal",
      notification: {
        channelId: getChannelId(notification.type),
        icon: "ic_notification",
        color: "#FFD700",
      },
    },
  };

  await messaging.send(message);
  console.log("Message sent to topic:", topic);
}

/**
 * Build FCM message for multicast sending.
 */
function buildFcmMessage(notification, tokens) {
  return {
    tokens: tokens,
    data: buildDataPayload(notification),
    android: {
      priority: notification.priority === "high" ? "high" : "normal",
      notification: {
        channelId: getChannelId(notification.type),
        icon: "ic_notification",
        color: "#FFD700",
        sound: "default",
      },
    },
    apns: {
      payload: {
        aps: {
          alert: {
            title: notification.title,
            body: notification.body,
          },
          sound: "default",
          badge: 1,
        },
      },
    },
  };
}

/**
 * Build data payload for FCM message.
 * Data messages are handled by our app for full control.
 */
function buildDataPayload(notification) {
  const data = {
    type: notification.type || "unknown",
    title: notification.title || "",
    body: notification.body || "",
    timestamp: String(
      notification.timestamp ? notification.timestamp.toMillis() : Date.now()
    ),
  };

  // Add optional fields if present
  if (notification.postId) data.post_id = notification.postId;
  if (notification.senderId) data.sender_id = notification.senderId;
  if (notification.senderName) data.sender_name = notification.senderName;
  if (notification.senderAvatar) data.sender_avatar = notification.senderAvatar;
  if (notification.imageUrl) data.image_url = notification.imageUrl;
  if (notification.chatId) data.chat_id = notification.chatId;
  if (notification.targetScreen) data.target_screen = notification.targetScreen;
  if (notification.action) data.action = notification.action;
  if (notification.priority) data.priority = notification.priority;

  return data;
}

/**
 * Get notification channel ID for Android.
 */
function getChannelId(type) {
  const channelMap = {
    new_content: "locket_new_content",
    interaction: "locket_interactions",
    friend_connection: "locket_friends",
    reminder: "locket_reminders",
    system_announcement: "locket_system",
    chat_message: "locket_chat",
  };
  return channelMap[type] || "locket_default";
}

/**
 * Update notification document status.
 */
async function updateNotificationStatus(notificationId, status, error = null) {
  const update = {
    status: status,
    processedAt: admin.firestore.FieldValue.serverTimestamp(),
  };
  if (error) update.error = error;

  await db.collection("notifications").doc(notificationId).update(update);
}

/**
 * Trigger when a new post is created.
 * Sends notification to all friends of the poster.
 */
exports.onNewPost = functions.firestore
  .document("posts/{postId}")
  .onCreate(async (snap, context) => {
    const post = snap.data();
    const postId = context.params.postId;

    console.log("New post created:", postId);

    // Get poster info
    const posterDoc = await db.collection("users").doc(post.userId).get();
    if (!posterDoc.exists) return;

    const poster = posterDoc.data();

    // Create notification for friends
    const friends = poster.friends || [];
    if (friends.length === 0) return;

    const batch = db.batch();

    for (const friendId of friends) {
      // Check if friend should see this post (visibleTo)
      if (
        post.visibleTo &&
        post.visibleTo.length > 0 &&
        !post.visibleTo.includes(friendId)
      ) {
        continue;
      }

      const notificationRef = db.collection("notifications").doc();
      batch.set(notificationRef, {
        type: "new_content",
        targetUserId: friendId,
        title: `${poster.displayName || "Someone"} just shared a new moment`,
        body: post.caption || "Tap to see what's new!",
        postId: postId,
        senderId: post.userId,
        senderName: poster.displayName,
        senderAvatar: poster.photoUrl,
        imageUrl: post.imageUrl,
        targetScreen: "post_detail",
        priority: "high",
        status: "pending",
        timestamp: admin.firestore.FieldValue.serverTimestamp(),
      });
    }

    await batch.commit();
    console.log(`Created notifications for ${friends.length} friends`);
  });

/**
 * Trigger when a reaction is added to a post.
 */
exports.onNewReaction = functions.firestore
  .document("posts/{postId}/reactions/{reactionId}")
  .onCreate(async (snap, context) => {
    const reaction = snap.data();
    const postId = context.params.postId;

    // Get post info
    const postDoc = await db.collection("posts").doc(postId).get();
    if (!postDoc.exists) return;

    const post = postDoc.data();

    // Don't notify if user reacted to their own post
    if (post.userId === reaction.userId) return;

    // Get reactor info
    const reactorDoc = await db.collection("users").doc(reaction.userId).get();
    const reactor = reactorDoc.exists ? reactorDoc.data() : {};

    // Create notification
    await db.collection("notifications").add({
      type: "interaction",
      targetUserId: post.userId,
      title: `${reactor.displayName || "Someone"} reacted to your moment`,
      body: `${reaction.emoji || "❤️"} to your post`,
      postId: postId,
      senderId: reaction.userId,
      senderName: reactor.displayName,
      senderAvatar: reactor.photoUrl,
      action: "reaction",
      targetScreen: "post_detail",
      priority: "high",
      status: "pending",
      timestamp: admin.firestore.FieldValue.serverTimestamp(),
    });
  });

/**
 * Trigger when a friend request is sent.
 */
exports.onFriendRequest = functions.firestore
  .document("users/{userId}")
  .onUpdate(async (change, context) => {
    const before = change.before.data();
    const after = change.after.data();
    const userId = context.params.userId;

    // Check for new incoming requests
    const beforeRequests = before.incomingRequests || [];
    const afterRequests = after.incomingRequests || [];

    // Find new requests
    const newRequests = afterRequests.filter(
      (r) => !beforeRequests.includes(r)
    );

    for (const senderId of newRequests) {
      // Get sender info
      const senderDoc = await db.collection("users").doc(senderId).get();
      const sender = senderDoc.exists ? senderDoc.data() : {};

      await db.collection("notifications").add({
        type: "friend_connection",
        targetUserId: userId,
        title: "Friend Request",
        body: `${sender.displayName || "Someone"} wants to be your friend`,
        senderId: senderId,
        senderName: sender.displayName,
        senderAvatar: sender.photoUrl,
        action: "friend_request",
        targetScreen: "friends",
        priority: "high",
        status: "pending",
        timestamp: admin.firestore.FieldValue.serverTimestamp(),
      });
    }

    // Check for new friends (accepted requests)
    const beforeFriends = before.friends || [];
    const afterFriends = after.friends || [];

    const newFriends = afterFriends.filter((f) => !beforeFriends.includes(f));

    for (const friendId of newFriends) {
      // Get friend info
      const friendDoc = await db.collection("users").doc(friendId).get();
      const friend = friendDoc.exists ? friendDoc.data() : {};

      // Check if this was from accepting a request (friendId was in sentRequests)
      const beforeSent = before.sentRequests || [];
      if (beforeSent.includes(friendId)) {
        // The other user accepted our request
        await db.collection("notifications").add({
          type: "friend_connection",
          targetUserId: userId,
          title: "Friend Request Accepted",
          body: `${
            friend.displayName || "Someone"
          } accepted your friend request!`,
          senderId: friendId,
          senderName: friend.displayName,
          senderAvatar: friend.photoUrl,
          action: "friend_accepted",
          targetScreen: "profile",
          priority: "high",
          status: "pending",
          timestamp: admin.firestore.FieldValue.serverTimestamp(),
        });
      }
    }
  });

/**
 * Trigger when a new chat message is sent.
 */
exports.onNewMessage = functions.firestore
  .document("chats/{chatId}/messages/{messageId}")
  .onCreate(async (snap, context) => {
    const message = snap.data();
    const chatId = context.params.chatId;

    if (!message.receiverId || !message.senderId) return;

    // Get sender info
    const senderDoc = await db.collection("users").doc(message.senderId).get();
    const sender = senderDoc.exists ? senderDoc.data() : {};

    // Create notification
    await db.collection("notifications").add({
      type: "chat_message",
      targetUserId: message.receiverId,
      title: sender.displayName || "New Message",
      body: truncateMessage(
        message.content || message.text || "Sent you a message"
      ),
      chatId: chatId,
      senderId: message.senderId,
      senderName: sender.displayName,
      senderAvatar: sender.photoUrl,
      targetScreen: "chat",
      priority: "high",
      status: "pending",
      timestamp: admin.firestore.FieldValue.serverTimestamp(),
    });
  });

/**
 * Scheduled function to send daily reminders.
 * Runs every day at 6 PM UTC.
 */
exports.sendDailyReminders = functions.pubsub
  .schedule("0 18 * * *")
  .timeZone("UTC")
  .onRun(async (context) => {
    console.log("Sending daily reminders...");

    // Get users who haven't posted today
    const today = new Date();
    today.setHours(0, 0, 0, 0);

    const usersSnapshot = await db.collection("users").get();
    const batch = db.batch();
    let count = 0;

    for (const doc of usersSnapshot.docs) {
      const user = doc.data();

      // Check if user has posted today
      const lastPostDate = user.lastPostDate
        ? user.lastPostDate.toDate()
        : null;

      if (!lastPostDate || lastPostDate < today) {
        // User hasn't posted today
        const notificationRef = db.collection("notifications").doc();
        batch.set(notificationRef, {
          type: "reminder",
          targetUserId: doc.id,
          title: "Time to share! 📸",
          body: "Your friends miss you! Share a moment today.",
          targetScreen: "camera",
          priority: "default",
          status: "pending",
          timestamp: admin.firestore.FieldValue.serverTimestamp(),
        });
        count++;
      }
    }

    if (count > 0) {
      await batch.commit();
      console.log(`Sent ${count} daily reminders`);
    }
  });

/**
 * Utility function to truncate long messages.
 */
function truncateMessage(message, maxLength = 100) {
  if (!message) return "";
  if (message.length <= maxLength) return message;
  return message.substring(0, maxLength - 3) + "...";
}

/**
 * Clean up old notifications (older than 7 days).
 * Runs daily at midnight.
 */
exports.cleanupOldNotifications = functions.pubsub
  .schedule("0 0 * * *")
  .timeZone("UTC")
  .onRun(async (context) => {
    const cutoff = new Date();
    cutoff.setDate(cutoff.getDate() - 7);

    const oldNotifications = await db
      .collection("notifications")
      .where("timestamp", "<", cutoff)
      .where("status", "in", ["sent", "failed"])
      .limit(500)
      .get();

    if (oldNotifications.empty) {
      console.log("No old notifications to clean up");
      return;
    }

    const batch = db.batch();
    oldNotifications.forEach((doc) => batch.delete(doc.ref));
    await batch.commit();

    console.log(`Cleaned up ${oldNotifications.size} old notifications`);
  });
