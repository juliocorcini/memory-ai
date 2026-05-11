package com.memoryai.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.memoryai.core.database.entity.MemoryEntity
import com.memoryai.core.database.entity.MemoryPeopleEntity
import com.memoryai.core.database.entity.PersonEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(person: PersonEntity)

    @Update
    suspend fun update(person: PersonEntity)

    @Query("SELECT * FROM people WHERE id = :id")
    suspend fun getById(id: String): PersonEntity?

    @Query("SELECT * FROM people ORDER BY memory_count DESC")
    fun observeAll(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM people ORDER BY memory_count DESC, name COLLATE NOCASE ASC")
    fun observeAllWithCount(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM people WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun getByName(name: String): PersonEntity?

    @Query("SELECT * FROM people WHERE name LIKE '%' || :query || '%'")
    suspend fun searchByName(query: String): List<PersonEntity>

    @Query("UPDATE people SET memory_count = memory_count + 1, updated_at = :updatedAt WHERE id = :id")
    suspend fun incrementMemoryCount(id: String, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT COUNT(*) FROM memory_people WHERE memory_id = :memoryId AND person_id = :personId")
    suspend fun countMemoryPeopleLink(memoryId: String, personId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemoryPeople(link: MemoryPeopleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemoryPeopleAll(links: List<MemoryPeopleEntity>)

    @Query(
        """
        SELECT p.* FROM people p
        JOIN memory_people mp ON p.id = mp.person_id
        WHERE mp.memory_id = :memoryId
        """
    )
    suspend fun getPeopleForMemory(memoryId: String): List<PersonEntity>

    @Query("DELETE FROM people WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query(
        """
        SELECT m.* FROM memories m
        INNER JOIN memory_people mp ON m.id = mp.memory_id
        WHERE mp.person_id = :personId AND m.deleted_at IS NULL AND m.status = 'active'
        ORDER BY m.created_at DESC
        """
    )
    fun observeMemoriesForPerson(personId: String): Flow<List<MemoryEntity>>

    @Query(
        """
        SELECT * FROM people
        WHERE name LIKE '%' || :query || '%' OR relationship LIKE '%' || :query || '%'
        ORDER BY memory_count DESC
        """
    )
    fun searchPeople(query: String): Flow<List<PersonEntity>>
}
