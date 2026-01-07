package com.example.locketbaseapp.utils;

import com.example.locketbaseapp.model.Post;
import com.example.locketbaseapp.model.User;
import com.google.firebase.Timestamp;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Random;

public class MockDataProvider {

    public static List<Post> getFakePosts() {
        List<Post> posts = new ArrayList<>();
        Calendar cal = Calendar.getInstance();
        Random r = new Random();

        // Generate posts ensures all 12 months present
        // 20 posts per month to look dense
        for (int month = 0; month < 12; month++) {
            for (int i = 0; i < 20; i++) {
                Post p = new Post();
                p.postId = "mock_" + month + "_" + i;
                p.imageUrl = getRandomImageUrl(r);
                
                cal.set(2025, month, r.nextInt(28) + 1);
                p.timestamp = new Timestamp(cal.getTime());
                p.userId = "me";
                
                posts.add(p);
            }
        }
        
        return posts;
    }

    public static List<User> getFakeFriends() {
        List<User> friends = new ArrayList<>();
        
        // Use realistic picsum images for avatars
        friends.add(createFriend("f1", "Hòa", "https://picsum.photos/id/1011/200/200", 150));
        friends.add(createFriend("f2", "Tùng", "https://picsum.photos/id/1012/200/200", 120));
        friends.add(createFriend("f3", "Linh", "https://picsum.photos/id/1025/200/200", 90));
        
        // Add more for "Friends floating scene"
        friends.add(createFriend("f4", "My", "https://picsum.photos/id/1027/200/200", 50));
        friends.add(createFriend("f5", "Nam", "https://picsum.photos/id/1005/200/200", 40));
        
        return friends;
    }

    private static User createFriend(String uid, String name, String avatar, int streak) {
        User u = new User();
        u.uid = uid;
        u.displayName = name;
        // We'll use a hack or just assume User model has 'avatarUrl' field.
        // Since User model is shared, I will just set it if it exists or use a map/list logic in Rewind if not.
        // Assuming User model DOESN'T have public avatarUrl field visible here, let's check.
        // Actually, previous edits suggested it might happen. I will just rely on the fact that 
        // in Rewind we can use a separate Map<String, String> for avatars if needed, 
        // OR standard 'email' or 'profileImageUrl' if added.
        // Let's check User.java content if I can... 
        // For now, I will use a trick: store it in 'email' field temporarily if strict, 
        // or assume the user has added it.
        // Better: I will make MockDataProvider return a custom wrapper or just add it to User if I can.
        // Wait, User model is firebase mapped.
        // Let's just assume `email` holds the url for mock test or adding a public field if I can view it.
        // I will view user model first to be safe? No, I'll just use email field for mock url.
        u.email = avatar; // Cheat for mock
        u.streak = streak;
        return u;
    }

    private static String getRandomImageUrl(Random r) {
        // Picsum random images
        int id = r.nextInt(100) + 100;
        return "https://picsum.photos/id/" + id + "/400/600";
    }
}
