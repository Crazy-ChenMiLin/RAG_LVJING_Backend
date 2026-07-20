package com.tongji.document.mapper;

import com.tongji.document.model.DocumentChunk;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface DocumentChunkMapper {

    @Insert("""
        INSERT INTO document_chunk (id, document_id, page, chunk_index, content,
            start_offset, end_offset, created_at)
        VALUES (#{id}, #{documentId}, #{page}, #{chunkIndex}, #{content},
            #{startOffset}, #{endOffset}, NOW())
    """)
    void insert(DocumentChunk chunk);

    @Insert("""
        <script>
        INSERT INTO document_chunk (id, document_id, page, chunk_index, content,
            start_offset, end_offset, created_at) VALUES
        <foreach collection='chunks' item='c' separator=','>
            (#{c.id}, #{c.documentId}, #{c.page}, #{c.chunkIndex}, #{c.content},
             #{c.startOffset}, #{c.endOffset}, NOW())
        </foreach>
        </script>
    """)
    void batchInsert(@Param("chunks") List<DocumentChunk> chunks);

    @Delete("DELETE FROM document_chunk WHERE document_id = #{documentId}")
    void deleteByDocumentId(String documentId);

    @Select("SELECT * FROM document_chunk WHERE document_id = #{documentId} ORDER BY page, chunk_index")
    List<DocumentChunk> findByDocumentId(String documentId);

    @Select("SELECT COUNT(*) FROM document_chunk WHERE document_id = #{documentId}")
    int countByDocumentId(String documentId);
}
