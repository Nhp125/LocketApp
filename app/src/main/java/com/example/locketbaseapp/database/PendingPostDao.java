package com.example.locketbaseapp.database;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;

import com.example.locketbaseapp.model.PendingPost;

import java.util.List;

@Dao
public interface PendingPostDao {
    @Insert
    void insert(PendingPost post);

    @Query("SELECT * FROM pending_posts ORDER BY createdAt ASC")
    List<PendingPost> getAllPendingPosts();

    @Delete
    void delete(PendingPost post);
}
