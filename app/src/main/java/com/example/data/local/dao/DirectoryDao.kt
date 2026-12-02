package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.ContactEntity
import com.example.data.local.entity.DocumentEntity
import com.example.data.local.entity.LocationEntity
import com.example.data.local.entity.MeetingEntity
import com.example.data.local.entity.NoteEntity
import com.example.data.local.entity.ParticipantEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DirectoryDao {
    // --- Contacts ---
    @Query("SELECT * FROM contacts ORDER BY fullName ASC")
    fun observeAllContacts(): Flow<List<ContactEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: ContactEntity): Long

    @Update
    suspend fun updateContact(contact: ContactEntity)

    @Query("DELETE FROM contacts WHERE id = :id")
    suspend fun deleteContact(id: Long)

    // --- Lieux & Adresses ---
    @Query("SELECT * FROM locations ORDER BY name ASC")
    fun observeAllLocations(): Flow<List<LocationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocation(location: LocationEntity): Long

    @Update
    suspend fun updateLocation(location: LocationEntity)

    @Query("DELETE FROM locations WHERE id = :id")
    suspend fun deleteLocation(id: Long)

    // --- Réunions & Participants ---
    @Query("SELECT * FROM meetings ORDER BY dateEpochDay DESC, timeMinutes DESC")
    fun observeAllMeetings(): Flow<List<MeetingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeeting(meeting: MeetingEntity): Long

    @Update
    suspend fun updateMeeting(meeting: MeetingEntity)

    @Query("DELETE FROM meetings WHERE id = :id")
    suspend fun deleteMeeting(id: Long)

    @Query("SELECT * FROM participants ORDER BY fullName ASC")
    fun observeAllParticipants(): Flow<List<ParticipantEntity>>

    @Query("SELECT * FROM participants WHERE meetingId = :meetingId")
    suspend fun getParticipantsForMeeting(meetingId: Long): List<ParticipantEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParticipant(participant: ParticipantEntity): Long

    @Query("DELETE FROM participants WHERE id = :id")
    suspend fun deleteParticipant(id: Long)

    // --- Notes & Documents ---
    @Query("SELECT * FROM notes WHERE isArchived = 0 ORDER BY updatedAtMillis DESC")
    fun observeActiveNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY updatedAtMillis DESC")
    fun observeAllNotes(): Flow<List<NoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity): Long

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNote(id: Long)

    @Query("SELECT * FROM documents ORDER BY createdAtMillis DESC")
    fun observeAllDocuments(): Flow<List<DocumentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: DocumentEntity): Long

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteDocument(id: Long)
}
