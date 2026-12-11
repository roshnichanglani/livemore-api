package com.roshni.livemoreapi.repository;

public interface SlugifiedRepository {
    boolean existsBySlug(String slug);
}
