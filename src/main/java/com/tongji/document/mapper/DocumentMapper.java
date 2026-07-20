package com.tongji.document.mapper;

import com.tongji.document.model.DocumentEntity;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface DocumentMapper {

    @Select("SELECT * FROM document ORDER BY COALESCE(last_opened_at, updated_at) DESC")
    List<DocumentEntity> findAll();

    @Select("SELECT * FROM document WHERE id = #{id}")
    DocumentEntity findById(String id);

    @Insert("""
        INSERT INTO document (id, name, original_name, size, status, page_count,
            storage_path, error_message, created_at, updated_at, last_opened_at)
        VALUES (#{id}, #{name}, #{originalName}, #{size}, #{status}, #{pageCount},
            #{storagePath}, #{errorMessage}, #{createdAt}, #{updatedAt}, #{lastOpenedAt})
    """)
    void insert(DocumentEntity doc);

    @Update("""
        UPDATE document SET name = #{name}, original_name = #{originalName},
            status = #{status}, page_count = #{pageCount}, error_message = #{errorMessage},
            updated_at = #{updatedAt}, last_opened_at = #{lastOpenedAt}
        WHERE id = #{id}
    """)
    void update(DocumentEntity doc);

    @Update("UPDATE document SET status = #{status}, error_message = #{errorMessage}, updated_at = NOW() WHERE id = #{id}")
    void updateStatus(@Param("id") String id, @Param("status") String status, @Param("errorMessage") String errorMessage);

    @Update("UPDATE document SET page_count = #{pageCount}, status = #{status}, updated_at = NOW() WHERE id = #{id}")
    void updatePageCountAndStatus(@Param("id") String id, @Param("pageCount") int pageCount, @Param("status") String status);

    @Delete("DELETE FROM document WHERE id = #{id}")
    void delete(String id);
}
