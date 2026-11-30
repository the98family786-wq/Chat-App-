const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();

const DATABASE_ID = "ai-studio-android-the98cha-66b47f3c-c2ae-420d-91ab-11f49b5a08e1";
const db = getFirestore(DATABASE_ID);

async function getUserTokens(uid) {
  const snap = await db.collection("users").document(uid).collection("devices").get();
  return snap.docs.map((d) => d.data().fcmToken).filter(Boolean);
}

async function getUserNotificationSettings(uid) {
  const doc = await db.collection("users").document(uid).collection("settings").doc("preferences").get();
  return doc.exists ? doc.data() : {};
}

// 1. New Private or Group Message Notification
exports.onNewChatMessage = onDocumentCreated(
  {
    database: DATABASE_ID,
    document: "chats/{chatId}/messages/{messageId}",
  },
  async (event) => {
    const msg = event.data?.data();
    if (!msg) return;

    const chatId = event.params.chatId;
    const senderUid = msg.senderUid;
    const chatDoc = await db.collection("chats").doc(chatId).get();
    const chat = chatDoc.exists ? chatDoc.data() : {};
    const isGroup = chat.chatType === "GROUP" || chat.chatType === "ANNOUNCEMENT";
    const recipients = (msg.memberUids || []).filter((uid) => uid !== senderUid);

    for (const recipientUid of recipients) {
      const prefDoc = await db.collection("users").doc(recipientUid).collection("chat_prefs").doc(chatId).get();
      if (prefDoc.exists && prefDoc.data().muted === true) continue;

      const settings = await getUserNotificationSettings(recipientUid);
      if (isGroup && settings.groupNotifications === false) continue;
      if (!isGroup && settings.messageNotifications === false) continue;

      const tokens = await getUserTokens(recipientUid);
      if (tokens.length === 0) continue;

      const showPreview = settings.notificationPreviews !== false;
      const body = showPreview
        ? (msg.text || `[${msg.messageType || "Media"}]`)
        : "New message";

      await getMessaging().sendEachForMulticast({
        tokens,
        data: {
          type: isGroup ? "GROUP_MESSAGE" : "PRIVATE_MESSAGE",
          chatId,
          senderUid,
          senderName: msg.senderName || "THE98 CHAT",
          chatTitle: isGroup ? (chat.title || "Group") : (msg.senderName || "THE98 CHAT"),
          preview: body,
        },
        android: {
          priority: "high",
          notification: {
            channelId: isGroup ? "the98_groups" : "the98_messages",
            title: isGroup ? `${chat.title || "Group"} • ${msg.senderName || ""}` : (msg.senderName || "New Message"),
            body,
          },
        },
      });
    }
  }
);

// 2. Incoming Audio / Video Call Notification
exports.onIncomingCall = onDocumentCreated(
  {
    database: DATABASE_ID,
    document: "calls/{callId}",
  },
  async (event) => {
    const call = event.data?.data();
    if (!call || call.status !== "RINGING") return;

    const calleeUid = call.calleeUid;
    const settings = await getUserNotificationSettings(calleeUid);
    if (settings.callNotifications === false) return;

    const tokens = await getUserTokens(calleeUid);
    if (tokens.length === 0) return;

    const isVideo = call.callType === "VIDEO";
    await getMessaging().sendEachForMulticast({
      tokens,
      data: {
        type: isVideo ? "INCOMING_VIDEO_CALL" : "INCOMING_AUDIO_CALL",
        callId: event.params.callId,
        callerUid: call.callerUid,
        callerName: call.callerName || "Incoming Call",
        callType: call.callType,
      },
      android: {
        priority: "high",
        notification: {
          channelId: "the98_calls",
          title: isVideo ? "Incoming Video Call" : "Incoming Audio Call",
          body: `${call.callerName || "THE98 User"} is calling...`,
        },
      },
    });
  }
);

// 3. New Friend Request Notification
exports.onFriendRequest = onDocumentCreated(
  {
    database: DATABASE_ID,
    document: "friend_requests/{requestId}",
  },
  async (event) => {
    const req = event.data?.data();
    if (!req || req.status !== "PENDING") return;

    const tokens = await getUserTokens(req.toUid);
    if (tokens.length === 0) return;

    await getMessaging().sendEachForMulticast({
      tokens,
      data: {
        type: "FRIEND_REQUEST",
        requestId: event.params.requestId,
        fromUid: req.fromUid,
        fromName: req.fromName || "New Connection",
      },
      android: {
        priority: "high",
        notification: {
          channelId: "the98_social",
          title: "New Friend Request",
          body: `${req.fromName || "Someone"} (@${req.fromUsername || "user"}) wants to connect`,
        },
      },
    });
  }
);
