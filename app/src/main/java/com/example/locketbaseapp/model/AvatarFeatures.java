package com.example.locketbaseapp.model;
import com.google.gson.annotations.SerializedName;

public class AvatarFeatures {
    public String gender;

    @SerializedName("ethnicity")
    public String ethnicity; // Quan trọng: Châu Á, Phi, Âu...

    @SerializedName("age_group")
    public String ageGroup;

    @SerializedName("skin_tone_desc")
    public String skinToneDesc; // Màu da cụ thể

    @SerializedName("face_shape") public String faceShape;
    @SerializedName("nose_shape") public String noseShape; // Mũi
    @SerializedName("lip_shape") public String lipShape;   // Môi

    @SerializedName("eye_shape") public String eyeShape;
    @SerializedName("eye_color") public String eyeColor;

    @SerializedName("hair_texture") public String hairTexture; // Chất tóc
    @SerializedName("hair_style") public String hairStyle;
    @SerializedName("hair_length") public String hairLength;
    @SerializedName("hair_volume") public String hairVolume;
    @SerializedName("hair_color") public String hairColor;

    @SerializedName("distinctive_features") public String distinctiveFeatures;

    @SerializedName("clothing_desc") public String clothingDesc;
    public String glasses;
    public String headwear;
    public String accessories;
}