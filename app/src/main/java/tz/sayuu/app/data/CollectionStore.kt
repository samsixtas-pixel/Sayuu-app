package tz.sayuu.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import tz.sayuu.app.domain.FarmerCardBuilder
import tz.sayuu.app.domain.MilkCalculator
import tz.sayuu.app.domain.SettlementCalculator
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

/**
 * Local SQLite source of truth for offline-first milk collection.
 * Quantities are stored as exact integer millilitres; money uses integer TSh.
 * Versioned non-destructive migrations preserve all existing user records.
 */
class CollectionStore(context: Context) : SQLiteOpenHelper(context.applicationContext, "sayuu.db", null, 3) {

    data class Customer(
        val id: Long,
        val name: String,
        val card: String,
        val phone: String,
        val altPhone: String = "",
        val gender: String = "",
        val registeredAt: String = "",
        val village: String = "",
        val ward: String = "",
        val district: String = "",
        val collectionPoint: String = "",
        val photoUri: String = "",
        val gpsLat: String = "",
        val gpsLng: String = "",
        val notes: String = "",
        val isActive: Boolean = true,
        val monthlyMillilitres: Long = 0L
    ) {
        override fun toString(): String = "$name ($card)"
    }

    data class Entry(
        val id: Long,
        val customerId: Long,
        val name: String,
        val card: String,
        val phone: String,
        val area: String,
        val date: String,
        val session: String,
        val millilitres: Long,
        val referenceUuid: String,
        val quality: String,
        val collectionPoint: String,
        val gpsLat: String,
        val gpsLng: String,
        val photoUri: String,
        val collectorName: String,
        val notes: String,
        val syncStatus: String,
        val syncError: String,
        val createdAt: Long,
        val updatedAt: Long,
        val isReversed: Boolean = false
    )

    data class DashboardStats(
        val todayTotalMl: Long,
        val todayMorningMl: Long,
        val todayEveningMl: Long,
        val todayDeliveries: Int,
        val todayFarmersServed: Int,
        val activeFarmersCount: Int,
        val totalFarmersCount: Int,
        val totalCollectionsCount: Int,
        val sevenDayTotalMl: Long,
        val dailyBars: List<DayBar>
    )

    data class DayBar(
        val dateKey: String,
        val label: String,
        val totalMl: Long,
        val morningMl: Long,
        val eveningMl: Long
    )

    data class FarmerStats(
        val totalMl: Long,
        val morningMl: Long,
        val eveningMl: Long,
        val deliveryCount: Int,
        val avgMl: Long,
        val monthMl: Long,
        val totalPaidTsh: Long
    )

    data class FarmerPerformance(
        val customerId: Long,
        val name: String,
        val card: String,
        val area: String,
        val totalMl: Long,
        val deliveryCount: Int,
        val avgMl: Long
    )

    data class NotificationItem(
        val id: Long,
        val title: String,
        val message: String,
        val category: String,
        val relatedType: String,
        val relatedId: Long,
        val isRead: Boolean,
        val createdAt: Long
    )

    data class PaymentItem(
        val id: Long,
        val customerId: Long,
        val customerName: String,
        val card: String,
        val monthKey: String,
        val amountTsh: Long,
        val entryType: String,
        val approvalStatus: String,
        val paymentMethod: String,
        val referenceCode: String,
        val notes: String,
        val createdAt: Long
    )

    data class PriceHistoryItem(
        val id: Long,
        val yearMonth: String,
        val oldPriceTsh: Long,
        val newPriceTsh: Long,
        val changedBy: String,
        val reason: String,
        val createdAt: Long
    )

    data class MonthlyPriceInfo(
        val yearMonth: String,
        val priceTsh: Long,
        val isClosed: Boolean,
        val hasExplicitPrice: Boolean
    )

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE customers (" +
                "id INTEGER PRIMARY KEY, " +
                "name TEXT NOT NULL CHECK(length(trim(name)) > 0), " +
                "card TEXT NOT NULL COLLATE NOCASE UNIQUE CHECK(length(trim(card)) > 0), " +
                "phone TEXT NOT NULL DEFAULT '', " +
                "alt_phone TEXT NOT NULL DEFAULT '', " +
                "gender TEXT NOT NULL DEFAULT '', " +
                "registered_at TEXT NOT NULL DEFAULT '', " +
                "village TEXT NOT NULL DEFAULT '', " +
                "ward TEXT NOT NULL DEFAULT '', " +
                "district TEXT NOT NULL DEFAULT '', " +
                "collection_point TEXT NOT NULL DEFAULT '', " +
                "photo_uri TEXT NOT NULL DEFAULT '', " +
                "gps_lat TEXT NOT NULL DEFAULT '', " +
                "gps_lng TEXT NOT NULL DEFAULT '', " +
                "notes TEXT NOT NULL DEFAULT '', " +
                "is_active INTEGER NOT NULL DEFAULT 1)"
        )
        db.execSQL(
            "CREATE TABLE collections (" +
                "id INTEGER PRIMARY KEY, " +
                "customer_id INTEGER NOT NULL REFERENCES customers(id) ON DELETE RESTRICT, " +
                "collection_date TEXT NOT NULL, " +
                "session TEXT NOT NULL CHECK(session IN ('MORNING','EVENING')), " +
                "millilitres INTEGER NOT NULL CHECK(millilitres > 0), " +
                "created_at INTEGER NOT NULL, " +
                "reference_uuid TEXT NOT NULL DEFAULT '', " +
                "quality TEXT NOT NULL DEFAULT 'GOOD', " +
                "collection_point TEXT NOT NULL DEFAULT '', " +
                "gps_lat TEXT NOT NULL DEFAULT '', " +
                "gps_lng TEXT NOT NULL DEFAULT '', " +
                "photo_uri TEXT NOT NULL DEFAULT '', " +
                "collector_name TEXT NOT NULL DEFAULT '', " +
                "notes TEXT NOT NULL DEFAULT '', " +
                "sync_status TEXT NOT NULL DEFAULT 'LOCAL_ONLY', " +
                "sync_error TEXT NOT NULL DEFAULT '', " +
                "updated_at INTEGER NOT NULL DEFAULT 0, " +
                "idempotency_key TEXT NOT NULL DEFAULT '', " +
                "is_reversed INTEGER NOT NULL DEFAULT 0, " +
                "reversed_collection_id INTEGER NOT NULL DEFAULT 0)"
        )
        db.execSQL("CREATE INDEX collections_date_idx ON collections(collection_date, customer_id)")
        createSecondaryTables(db)
        createFinanceAndBackupTables(db)
        seedWelcomeNotification(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            val customerColumns = listOf(
                "alt_phone TEXT NOT NULL DEFAULT ''",
                "gender TEXT NOT NULL DEFAULT ''",
                "registered_at TEXT NOT NULL DEFAULT ''",
                "village TEXT NOT NULL DEFAULT ''",
                "ward TEXT NOT NULL DEFAULT ''",
                "district TEXT NOT NULL DEFAULT ''",
                "collection_point TEXT NOT NULL DEFAULT ''",
                "photo_uri TEXT NOT NULL DEFAULT ''",
                "gps_lat TEXT NOT NULL DEFAULT ''",
                "gps_lng TEXT NOT NULL DEFAULT ''",
                "notes TEXT NOT NULL DEFAULT ''",
                "is_active INTEGER NOT NULL DEFAULT 1"
            )
            customerColumns.forEach { col ->
                runCatching { db.execSQL("ALTER TABLE customers ADD COLUMN $col") }
            }
            val collectionColumns = listOf(
                "reference_uuid TEXT NOT NULL DEFAULT ''",
                "quality TEXT NOT NULL DEFAULT 'GOOD'",
                "collection_point TEXT NOT NULL DEFAULT ''",
                "gps_lat TEXT NOT NULL DEFAULT ''",
                "gps_lng TEXT NOT NULL DEFAULT ''",
                "photo_uri TEXT NOT NULL DEFAULT ''",
                "collector_name TEXT NOT NULL DEFAULT ''",
                "notes TEXT NOT NULL DEFAULT ''",
                "sync_status TEXT NOT NULL DEFAULT 'LOCAL_ONLY'",
                "sync_error TEXT NOT NULL DEFAULT ''",
                "updated_at INTEGER NOT NULL DEFAULT 0"
            )
            collectionColumns.forEach { col ->
                runCatching { db.execSQL("ALTER TABLE collections ADD COLUMN $col") }
            }
            createSecondaryTables(db)
        }
        if (oldVersion < 3) {
            val v3Collections = listOf(
                "idempotency_key TEXT NOT NULL DEFAULT ''",
                "is_reversed INTEGER NOT NULL DEFAULT 0",
                "reversed_collection_id INTEGER NOT NULL DEFAULT 0"
            )
            v3Collections.forEach { col ->
                runCatching { db.execSQL("ALTER TABLE collections ADD COLUMN $col") }
            }
            val v3Payments = listOf(
                "entry_type TEXT NOT NULL DEFAULT 'FINAL_PAYMENT'",
                "approval_status TEXT NOT NULL DEFAULT 'APPROVED'",
                "payment_method TEXT NOT NULL DEFAULT 'CASH'",
                "reference_code TEXT NOT NULL DEFAULT ''",
                "idempotency_key TEXT NOT NULL DEFAULT ''"
            )
            v3Payments.forEach { col ->
                runCatching { db.execSQL("ALTER TABLE payments ADD COLUMN $col") }
            }
            createFinanceAndBackupTables(db)
            // Normalize legacy placeholder sync statuses to honest LOCAL_ONLY
            db.execSQL("UPDATE collections SET sync_status = 'LOCAL_ONLY' WHERE sync_status IN ('PENDING','SYNCED','FAILED')")
        }
    }

    private fun createSecondaryTables(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS notifications (" +
                "id INTEGER PRIMARY KEY, " +
                "title TEXT NOT NULL, " +
                "message TEXT NOT NULL, " +
                "category TEXT NOT NULL DEFAULT 'SYSTEM', " +
                "related_type TEXT NOT NULL DEFAULT '', " +
                "related_id INTEGER NOT NULL DEFAULT 0, " +
                "is_read INTEGER NOT NULL DEFAULT 0, " +
                "created_at INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS payments (" +
                "id INTEGER PRIMARY KEY, " +
                "customer_id INTEGER NOT NULL REFERENCES customers(id) ON DELETE RESTRICT, " +
                "month_key TEXT NOT NULL, " +
                "amount_tsh INTEGER NOT NULL DEFAULT 0, " +
                "status TEXT NOT NULL DEFAULT 'PAID', " +
                "notes TEXT NOT NULL DEFAULT '', " +
                "created_at INTEGER NOT NULL, " +
                "entry_type TEXT NOT NULL DEFAULT 'FINAL_PAYMENT', " +
                "approval_status TEXT NOT NULL DEFAULT 'APPROVED', " +
                "payment_method TEXT NOT NULL DEFAULT 'CASH', " +
                "reference_code TEXT NOT NULL DEFAULT '', " +
                "idempotency_key TEXT NOT NULL DEFAULT '')"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS audit_logs (" +
                "id INTEGER PRIMARY KEY, " +
                "collection_id INTEGER NOT NULL, " +
                "audit_action TEXT NOT NULL, " +
                "details TEXT NOT NULL, " +
                "actor TEXT NOT NULL, " +
                "created_at INTEGER NOT NULL)"
        )
    }

    private fun createFinanceAndBackupTables(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS monthly_prices (" +
                "id INTEGER PRIMARY KEY, " +
                "year_month TEXT NOT NULL UNIQUE, " +
                "price_tsh INTEGER NOT NULL CHECK(price_tsh >= 0), " +
                "is_closed INTEGER NOT NULL DEFAULT 0, " +
                "updated_by TEXT NOT NULL DEFAULT '', " +
                "updated_at INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS price_history (" +
                "id INTEGER PRIMARY KEY, " +
                "year_month TEXT NOT NULL, " +
                "old_price_tsh INTEGER NOT NULL, " +
                "new_price_tsh INTEGER NOT NULL, " +
                "changed_by TEXT NOT NULL, " +
                "reason TEXT NOT NULL DEFAULT '', " +
                "created_at INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS backup_history (" +
                "id INTEGER PRIMARY KEY, " +
                "backup_type TEXT NOT NULL, " +
                "status TEXT NOT NULL, " +
                "record_count INTEGER NOT NULL DEFAULT 0, " +
                "byte_size INTEGER NOT NULL DEFAULT 0, " +
                "note TEXT NOT NULL DEFAULT '', " +
                "created_at INTEGER NOT NULL)"
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS payments_idem_idx ON payments(idempotency_key) WHERE idempotency_key <> ''")
    }

    private fun seedWelcomeNotification(db: SQLiteDatabase) {
        db.rawQuery("SELECT COUNT(*) FROM notifications", null).use { c ->
            if (c.moveToFirst() && c.getInt(0) == 0) {
                db.insert("notifications", null, ContentValues().apply {
                    put("title", "Local offline storage active")
                    put("message", "Farmers and milk deliveries are saved locally on this device. Configure VPS backup once the server endpoint is available.")
                    put("category", "SYSTEM")
                    put("related_type", "OFFLINE_INFO")
                    put("related_id", 0L)
                    put("is_read", 0)
                    put("created_at", System.currentTimeMillis())
                })
            }
        }
    }

    fun addCustomer(
        name: String,
        card: String,
        phone: String,
        altPhone: String = "",
        gender: String = "",
        registeredAt: String = todayString(),
        village: String = "",
        ward: String = "",
        district: String = "",
        collectionPoint: String = "",
        photoUri: String = "",
        gpsLat: String = "",
        gpsLng: String = "",
        notes: String = ""
    ): Long {
        val values = ContentValues().apply {
            put("name", name.trim())
            put("card", card.trim())
            put("phone", phone.trim())
            put("alt_phone", altPhone.trim())
            put("gender", gender.trim())
            put("registered_at", registeredAt.ifBlank { todayString() })
            put("village", village.trim())
            put("ward", ward.trim())
            put("district", district.trim())
            put("collection_point", collectionPoint.trim())
            put("photo_uri", photoUri)
            put("gps_lat", gpsLat)
            put("gps_lng", gpsLng)
            put("notes", notes.trim())
            put("is_active", 1)
        }
        return writableDatabase.insertOrThrow("customers", null, values)
    }

    fun updateCustomer(
        id: Long,
        name: String,
        phone: String,
        altPhone: String,
        gender: String,
        village: String,
        ward: String,
        district: String,
        collectionPoint: String,
        notes: String
    ) {
        val values = ContentValues().apply {
            put("name", name.trim())
            put("phone", phone.trim())
            put("alt_phone", altPhone.trim())
            put("gender", gender.trim())
            put("village", village.trim())
            put("ward", ward.trim())
            put("district", district.trim())
            put("collection_point", collectionPoint.trim())
            put("notes", notes.trim())
        }
        writableDatabase.update("customers", values, "id = ?", arrayOf(id.toString()))
    }

    fun setCustomerActive(id: Long, active: Boolean) {
        val values = ContentValues().apply { put("is_active", if (active) 1 else 0) }
        writableDatabase.update("customers", values, "id = ?", arrayOf(id.toString()))
    }

    fun customers(activeOnly: Boolean? = null): List<Customer> {
        val monthPrefix = todayString().substring(0, 7)
        val whereClause = when (activeOnly) {
            true -> "WHERE c.is_active = 1"
            false -> "WHERE c.is_active = 0"
            null -> ""
        }
        val sql = """
            SELECT c.id, c.name, c.card, c.phone, c.alt_phone, c.gender, c.registered_at,
                   c.village, c.ward, c.district, c.collection_point, c.photo_uri,
                   c.gps_lat, c.gps_lng, c.notes, c.is_active,
                   COALESCE((SELECT SUM(m.millilitres) FROM collections m
                             WHERE m.customer_id = c.id AND m.is_reversed = 0 AND m.collection_date LIKE ? || '%'), 0)
            FROM customers c
            $whereClause
            ORDER BY c.name COLLATE NOCASE, c.id
        """.trimIndent()
        val result = mutableListOf<Customer>()
        readableDatabase.rawQuery(sql, arrayOf(monthPrefix)).use { c ->
            while (c.moveToNext()) result.add(readCustomerRow(c))
        }
        return result
    }

    fun customerById(id: Long): Customer? {
        val monthPrefix = todayString().substring(0, 7)
        val sql = """
            SELECT c.id, c.name, c.card, c.phone, c.alt_phone, c.gender, c.registered_at,
                   c.village, c.ward, c.district, c.collection_point, c.photo_uri,
                   c.gps_lat, c.gps_lng, c.notes, c.is_active,
                   COALESCE((SELECT SUM(m.millilitres) FROM collections m
                             WHERE m.customer_id = c.id AND m.is_reversed = 0 AND m.collection_date LIKE ? || '%'), 0)
            FROM customers c
            WHERE c.id = ?
            LIMIT 1
        """.trimIndent()
        readableDatabase.rawQuery(sql, arrayOf(monthPrefix, id.toString())).use { c ->
            return if (c.moveToFirst()) readCustomerRow(c) else null
        }
    }

    private fun readCustomerRow(c: Cursor): Customer = Customer(
        id = c.getLong(0),
        name = c.getString(1),
        card = c.getString(2),
        phone = c.getString(3),
        altPhone = c.getString(4),
        gender = c.getString(5),
        registeredAt = c.getString(6),
        village = c.getString(7),
        ward = c.getString(8),
        district = c.getString(9),
        collectionPoint = c.getString(10),
        photoUri = c.getString(11),
        gpsLat = c.getString(12),
        gpsLng = c.getString(13),
        notes = c.getString(14),
        isActive = c.getInt(15) == 1,
        monthlyMillilitres = c.getLong(16)
    )

    fun addCollection(
        customerId: Long,
        date: String,
        session: String,
        millilitres: Long,
        quality: String = "GOOD",
        collectionPoint: String = "",
        gpsLat: String = "",
        gpsLng: String = "",
        photoUri: String = "",
        collectorName: String = "",
        notes: String = "",
        referenceUuid: String = generateReference(),
        idempotencyKey: String = ""
    ): Long {
        if (idempotencyKey.isNotBlank()) {
            readableDatabase.rawQuery(
                "SELECT id FROM collections WHERE idempotency_key = ? LIMIT 1",
                arrayOf(idempotencyKey)
            ).use { cur ->
                if (cur.moveToFirst()) return cur.getLong(0)
            }
        }
        val db = writableDatabase
        val ref = referenceUuid.ifBlank { generateReference() }
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            val values = ContentValues().apply {
                put("customer_id", customerId)
                put("collection_date", date)
                put("session", session)
                put("millilitres", millilitres)
                put("created_at", now)
                put("updated_at", now)
                put("reference_uuid", ref)
                put("quality", quality)
                put("collection_point", collectionPoint.trim())
                put("gps_lat", gpsLat)
                put("gps_lng", gpsLng)
                put("photo_uri", photoUri)
                put("collector_name", collectorName.trim())
                put("notes", notes.trim())
                put("sync_status", "LOCAL_ONLY")
                put("sync_error", "")
                put("idempotency_key", idempotencyKey)
                put("is_reversed", 0)
            }
            val id = db.insertOrThrow("collections", null, values)
            db.insert("notifications", null, ContentValues().apply {
                put("title", "Milk collection saved")
                put("message", "Saved ${MilkCalculator.formatMillilitresAsLitres(millilitres)} L ($session) on device under ref $ref.")
                put("category", "COLLECTION")
                put("related_type", "COLLECTION")
                put("related_id", id)
                put("is_read", 0)
                put("created_at", now)
            })
            db.setTransactionSuccessful()
            return id
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Auditable correction: preserves the original record marked is_reversed = 1,
     * creates a replacement record pointing to the original, and logs an audit event.
     * Refuses corrections in closed months.
     */
    fun correctCollectionAuditable(
        originalId: Long,
        newMillilitres: Long,
        newSession: String,
        newQuality: String,
        newNotes: String,
        reason: String,
        actor: String
    ): Boolean {
        val existing = collectionById(originalId) ?: return false
        val ym = existing.date.take(7)
        if (isMonthClosed(ym)) return false
        val db = writableDatabase
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            db.update(
                "collections",
                ContentValues().apply {
                    put("is_reversed", 1)
                    put("updated_at", now)
                },
                "id = ?",
                arrayOf(originalId.toString())
            )
            val replacementRef = "${existing.referenceUuid}-R"
            val newId = db.insertOrThrow(
                "collections",
                null,
                ContentValues().apply {
                    put("customer_id", existing.customerId)
                    put("collection_date", existing.date)
                    put("session", newSession)
                    put("millilitres", newMillilitres)
                    put("created_at", existing.createdAt)
                    put("updated_at", now)
                    put("reference_uuid", replacementRef)
                    put("quality", newQuality)
                    put("collection_point", existing.collectionPoint)
                    put("gps_lat", existing.gpsLat)
                    put("gps_lng", existing.gpsLng)
                    put("photo_uri", existing.photoUri)
                    put("collector_name", actor.ifBlank { existing.collectorName })
                    put("notes", newNotes.trim())
                    put("sync_status", "LOCAL_ONLY")
                    put("sync_error", "")
                    put("is_reversed", 0)
                    put("reversed_collection_id", originalId)
                }
            )
            db.insert("audit_logs", null, ContentValues().apply {
                put("collection_id", newId)
                put("audit_action", "CORRECTION_REVERSAL")
                put(
                    "details",
                    "Reversed #$originalId (${MilkCalculator.formatMillilitresAsLitres(existing.millilitres)}L, ${existing.session}) " +
                        "-> #$newId (${MilkCalculator.formatMillilitresAsLitres(newMillilitres)}L, $newSession). Reason: $reason"
                )
                put("actor", actor.ifBlank { "Collector" })
                put("created_at", now)
            })
            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

    fun hasCollection(customerId: Long, date: String, session: String): Boolean =
        readableDatabase.rawQuery(
            "SELECT 1 FROM collections WHERE customer_id = ? AND collection_date = ? AND session = ? AND is_reversed = 0 LIMIT 1",
            arrayOf(customerId.toString(), date, session)
        ).use { it.moveToFirst() }

    fun collections(date: String): List<Entry> =
        queryEntries("WHERE m.is_reversed = 0 AND m.collection_date = ?", arrayOf(date))

    fun recentCollections(limit: Int = 10): List<Entry> =
        queryEntries(
            "WHERE m.is_reversed = 0 ORDER BY m.created_at DESC, m.id DESC LIMIT ?",
            arrayOf(limit.toString()),
            includeOrder = false
        )

    fun collectionsForCustomer(customerId: Long): List<Entry> =
        queryEntries("WHERE m.is_reversed = 0 AND m.customer_id = ?", arrayOf(customerId.toString()))

    fun collectionsFiltered(
        query: String = "",
        session: String = "",
        quality: String = "",
        startDate: String = "",
        endDate: String = ""
    ): List<Entry> {
        val clauses = mutableListOf("m.is_reversed = 0")
        val args = mutableListOf<String>()
        if (query.isNotBlank()) {
            clauses.add("(c.name LIKE ? OR c.card LIKE ? OR m.reference_uuid LIKE ?)")
            val like = "%${query.trim()}%"
            args.add(like); args.add(like); args.add(like)
        }
        if (session.isNotBlank()) {
            clauses.add("m.session = ?")
            args.add(session)
        }
        if (quality.isNotBlank()) {
            clauses.add("m.quality = ?")
            args.add(quality)
        }
        if (startDate.isNotBlank()) {
            clauses.add("m.collection_date >= ?")
            args.add(startDate)
        }
        if (endDate.isNotBlank()) {
            clauses.add("m.collection_date <= ?")
            args.add(endDate)
        }
        val where = "WHERE " + clauses.joinToString(" AND ")
        return queryEntries(where, args.toTypedArray())
    }

    fun collectionById(id: Long): Entry? =
        queryEntries("WHERE m.id = ? LIMIT 1", arrayOf(id.toString()), includeOrder = false).firstOrNull()

    private fun queryEntries(whereOrTail: String, args: Array<String>, includeOrder: Boolean = true): List<Entry> {
        val order = if (includeOrder) "ORDER BY m.collection_date DESC, m.created_at DESC, m.id DESC" else ""
        val sql = """
            SELECT m.id, m.customer_id, c.name, c.card, c.phone,
                   COALESCE(NULLIF(c.village, ''), NULLIF(c.collection_point, ''), ''),
                   m.collection_date, m.session, m.millilitres,
                   CASE WHEN m.reference_uuid = '' THEN 'SY-' || m.id ELSE m.reference_uuid END,
                   m.quality,
                   COALESCE(NULLIF(m.collection_point, ''), c.collection_point, ''),
                   m.gps_lat, m.gps_lng, m.photo_uri, m.collector_name, m.notes,
                   m.sync_status, m.sync_error, m.created_at, m.updated_at, m.is_reversed
            FROM collections m
            JOIN customers c ON c.id = m.customer_id
            $whereOrTail
            $order
        """.trimIndent()
        val result = mutableListOf<Entry>()
        readableDatabase.rawQuery(sql, args).use { cur ->
            while (cur.moveToNext()) {
                result.add(
                    Entry(
                        id = cur.getLong(0),
                        customerId = cur.getLong(1),
                        name = cur.getString(2),
                        card = cur.getString(3),
                        phone = cur.getString(4),
                        area = cur.getString(5),
                        date = cur.getString(6),
                        session = cur.getString(7),
                        millilitres = cur.getLong(8),
                        referenceUuid = cur.getString(9),
                        quality = cur.getString(10),
                        collectionPoint = cur.getString(11),
                        gpsLat = cur.getString(12),
                        gpsLng = cur.getString(13),
                        photoUri = cur.getString(14),
                        collectorName = cur.getString(15),
                        notes = cur.getString(16),
                        syncStatus = cur.getString(17),
                        syncError = cur.getString(18),
                        createdAt = cur.getLong(19),
                        updatedAt = cur.getLong(20),
                        isReversed = cur.getInt(21) == 1
                    )
                )
            }
        }
        return result
    }

    fun farmerCard(customerId: Long, year: Int, month: Int): FarmerCardBuilder.FarmerMonthlyCard {
        val ym = "%04d-%02d".format(year, month)
        val points = mutableListOf<FarmerCardBuilder.CollectionPoint>()
        readableDatabase.rawQuery(
            """
            SELECT collection_date, session, millilitres
            FROM collections
            WHERE customer_id = ? AND is_reversed = 0 AND collection_date LIKE ? || '%'
            """.trimIndent(),
            arrayOf(customerId.toString(), ym)
        ).use { c ->
            while (c.moveToNext()) {
                points.add(FarmerCardBuilder.CollectionPoint(c.getString(0), c.getString(1), c.getLong(2)))
            }
        }
        return FarmerCardBuilder.build(year, month, points)
    }

    fun dashboardStats(today: String = todayString()): DashboardStats {
        var todayTotal = 0L
        var todayMorning = 0L
        var todayEvening = 0L
        var todayDeliveries = 0
        var todayFarmers = 0
        readableDatabase.rawQuery(
            """
            SELECT COALESCE(SUM(millilitres), 0),
                   COALESCE(SUM(CASE WHEN session = 'MORNING' THEN millilitres ELSE 0 END), 0),
                   COALESCE(SUM(CASE WHEN session = 'EVENING' THEN millilitres ELSE 0 END), 0),
                   COUNT(*),
                   COUNT(DISTINCT customer_id)
            FROM collections WHERE is_reversed = 0 AND collection_date = ?
            """.trimIndent(),
            arrayOf(today)
        ).use { c ->
            if (c.moveToFirst()) {
                todayTotal = c.getLong(0)
                todayMorning = c.getLong(1)
                todayEvening = c.getLong(2)
                todayDeliveries = c.getInt(3)
                todayFarmers = c.getInt(4)
            }
        }

        var activeFarmers = 0
        var totalFarmers = 0
        readableDatabase.rawQuery(
            "SELECT COUNT(*), COALESCE(SUM(CASE WHEN is_active = 1 THEN 1 ELSE 0 END), 0) FROM customers",
            null
        ).use { c ->
            if (c.moveToFirst()) {
                totalFarmers = c.getInt(0)
                activeFarmers = c.getInt(1)
            }
        }

        val totalCollections = totalCollectionsCount()
        val bars = weeklyBars(today)
        return DashboardStats(
            todayTotalMl = todayTotal,
            todayMorningMl = todayMorning,
            todayEveningMl = todayEvening,
            todayDeliveries = todayDeliveries,
            todayFarmersServed = todayFarmers,
            activeFarmersCount = activeFarmers,
            totalFarmersCount = totalFarmers,
            totalCollectionsCount = totalCollections,
            sevenDayTotalMl = bars.sumOf { it.totalMl },
            dailyBars = bars
        )
    }

    fun weeklyBars(endDate: String = todayString()): List<DayBar> {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayLabel = SimpleDateFormat("EEE", Locale.getDefault())
        val cal = Calendar.getInstance()
        runCatching { cal.time = sdf.parse(endDate)!! }
        val keys = mutableListOf<Pair<String, String>>()
        for (i in 6 downTo 0) {
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_MONTH, -i)
            keys.add(sdf.format(c.time) to dayLabel.format(c.time))
        }
        val firstKey = keys.first().first
        val map = mutableMapOf<String, Pair<Long, Long>>()
        readableDatabase.rawQuery(
            """
            SELECT collection_date,
                   COALESCE(SUM(CASE WHEN session = 'MORNING' THEN millilitres ELSE 0 END), 0),
                   COALESCE(SUM(CASE WHEN session = 'EVENING' THEN millilitres ELSE 0 END), 0)
            FROM collections
            WHERE is_reversed = 0 AND collection_date BETWEEN ? AND ?
            GROUP BY collection_date
            """.trimIndent(),
            arrayOf(firstKey, endDate)
        ).use { cur ->
            while (cur.moveToNext()) {
                map[cur.getString(0)] = cur.getLong(1) to cur.getLong(2)
            }
        }
        return keys.map { (key, label) ->
            val pair = map[key] ?: (0L to 0L)
            DayBar(key, label, pair.first + pair.second, pair.first, pair.second)
        }
    }

    fun farmerStats(customerId: Long): FarmerStats {
        val monthPrefix = todayString().substring(0, 7)
        var total = 0L; var morning = 0L; var evening = 0L; var count = 0; var monthMl = 0L
        readableDatabase.rawQuery(
            """
            SELECT COALESCE(SUM(millilitres), 0),
                   COALESCE(SUM(CASE WHEN session = 'MORNING' THEN millilitres ELSE 0 END), 0),
                   COALESCE(SUM(CASE WHEN session = 'EVENING' THEN millilitres ELSE 0 END), 0),
                   COUNT(*),
                   COALESCE(SUM(CASE WHEN collection_date LIKE ? || '%' THEN millilitres ELSE 0 END), 0)
            FROM collections WHERE is_reversed = 0 AND customer_id = ?
            """.trimIndent(),
            arrayOf(monthPrefix, customerId.toString())
        ).use { c ->
            if (c.moveToFirst()) {
                total = c.getLong(0); morning = c.getLong(1); evening = c.getLong(2)
                count = c.getInt(3); monthMl = c.getLong(4)
            }
        }
        var paidTsh = 0L
        readableDatabase.rawQuery(
            """
            SELECT COALESCE(SUM(amount_tsh), 0) FROM payments
            WHERE customer_id = ? AND month_key = ?
              AND entry_type IN ('ADVANCE_PAID','PARTIAL_PAYMENT','FINAL_PAYMENT','CORRECTION')
            """.trimIndent(),
            arrayOf(customerId.toString(), monthPrefix)
        ).use { c ->
            if (c.moveToFirst()) paidTsh = c.getLong(0)
        }
        val avg = if (count > 0) total / count else 0L
        return FarmerStats(total, morning, evening, count, avg, monthMl, paidTsh)
    }

    fun farmerPerformance(): List<FarmerPerformance> {
        val result = mutableListOf<FarmerPerformance>()
        readableDatabase.rawQuery(
            """
            SELECT c.id, c.name, c.card, COALESCE(NULLIF(c.village, ''), c.collection_point, ''),
                   COALESCE(SUM(CASE WHEN m.is_reversed = 0 THEN m.millilitres ELSE 0 END), 0) as total_ml,
                   COALESCE(SUM(CASE WHEN m.is_reversed = 0 AND m.id IS NOT NULL THEN 1 ELSE 0 END), 0) as cnt
            FROM customers c
            LEFT JOIN collections m ON m.customer_id = c.id
            GROUP BY c.id
            ORDER BY total_ml DESC, c.name COLLATE NOCASE
            """.trimIndent(),
            null
        ).use { c ->
            while (c.moveToNext()) {
                val totalMl = c.getLong(4)
                val cnt = c.getInt(5)
                result.add(
                    FarmerPerformance(
                        customerId = c.getLong(0),
                        name = c.getString(1),
                        card = c.getString(2),
                        area = c.getString(3),
                        totalMl = totalMl,
                        deliveryCount = cnt,
                        avgMl = if (cnt > 0) totalMl / cnt else 0L
                    )
                )
            }
        }
        return result
    }

    fun totalCollectionsCount(): Int =
        readableDatabase.rawQuery("SELECT COUNT(*) FROM collections WHERE is_reversed = 0", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }

    // --- Monthly Pricing & Closed Month Controls ---

    fun monthlyPriceInfo(yearMonth: String, defaultPriceTsh: Long): MonthlyPriceInfo {
        readableDatabase.rawQuery(
            "SELECT price_tsh, is_closed FROM monthly_prices WHERE year_month = ? LIMIT 1",
            arrayOf(yearMonth)
        ).use { c ->
            return if (c.moveToFirst()) {
                MonthlyPriceInfo(yearMonth, c.getLong(0), c.getInt(1) == 1, hasExplicitPrice = true)
            } else {
                MonthlyPriceInfo(yearMonth, defaultPriceTsh, isClosed = false, hasExplicitPrice = false)
            }
        }
    }

    fun isMonthClosed(yearMonth: String): Boolean =
        readableDatabase.rawQuery(
            "SELECT is_closed FROM monthly_prices WHERE year_month = ? LIMIT 1",
            arrayOf(yearMonth)
        ).use { it.moveToFirst() && it.getInt(0) == 1 }

    fun previewMonthlyPriceChange(
        yearMonth: String,
        defaultPriceTsh: Long,
        newPriceTsh: Long
    ): SettlementCalculator.PriceImpactPreview {
        val current = monthlyPriceInfo(yearMonth, defaultPriceTsh).priceTsh
        val perFarmerMl = mutableListOf<Long>()
        readableDatabase.rawQuery(
            """
            SELECT COALESCE(SUM(millilitres), 0)
            FROM collections
            WHERE is_reversed = 0 AND collection_date LIKE ? || '%'
            GROUP BY customer_id
            """.trimIndent(),
            arrayOf(yearMonth)
        ).use { c ->
            while (c.moveToNext()) perFarmerMl.add(c.getLong(0))
        }
        return SettlementCalculator.previewPriceChange(perFarmerMl, current, newPriceTsh)
    }

    fun updateMonthlyPrice(
        yearMonth: String,
        newPriceTsh: Long,
        defaultPriceTsh: Long,
        actor: String,
        reason: String
    ): Boolean {
        val current = monthlyPriceInfo(yearMonth, defaultPriceTsh)
        if (current.isClosed) return false
        val db = writableDatabase
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            val values = ContentValues().apply {
                put("year_month", yearMonth)
                put("price_tsh", newPriceTsh)
                put("is_closed", 0)
                put("updated_by", actor.ifBlank { "Owner" })
                put("updated_at", now)
            }
            db.insertWithOnConflict("monthly_prices", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            db.insert("price_history", null, ContentValues().apply {
                put("year_month", yearMonth)
                put("old_price_tsh", current.priceTsh)
                put("new_price_tsh", newPriceTsh)
                put("changed_by", actor.ifBlank { "Owner" })
                put("reason", reason.trim())
                put("created_at", now)
            })
            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

    fun closeMonth(yearMonth: String, defaultPriceTsh: Long, actor: String) {
        val current = monthlyPriceInfo(yearMonth, defaultPriceTsh)
        writableDatabase.insertWithOnConflict(
            "monthly_prices",
            null,
            ContentValues().apply {
                put("year_month", yearMonth)
                put("price_tsh", current.priceTsh)
                put("is_closed", 1)
                put("updated_by", actor.ifBlank { "Owner" })
                put("updated_at", System.currentTimeMillis())
            },
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun priceHistory(yearMonth: String): List<PriceHistoryItem> {
        val list = mutableListOf<PriceHistoryItem>()
        readableDatabase.rawQuery(
            "SELECT id, year_month, old_price_tsh, new_price_tsh, changed_by, reason, created_at FROM price_history WHERE year_month = ? ORDER BY created_at DESC",
            arrayOf(yearMonth)
        ).use { c ->
            while (c.moveToNext()) {
                list.add(PriceHistoryItem(c.getLong(0), c.getString(1), c.getLong(2), c.getLong(3), c.getString(4), c.getString(5), c.getLong(6)))
            }
        }
        return list
    }

    // --- Settlements & Atomic Ledger Entries ---

    fun monthlySettlements(yearMonth: String, defaultPriceTsh: Long): List<SettlementCalculator.FarmerSettlement> {
        val price = monthlyPriceInfo(yearMonth, defaultPriceTsh).priceTsh
        val allCustomers = customers()
        val mlByCustomer = mutableMapOf<Long, Long>()
        readableDatabase.rawQuery(
            """
            SELECT customer_id, COALESCE(SUM(millilitres), 0)
            FROM collections
            WHERE is_reversed = 0 AND collection_date LIKE ? || '%'
            GROUP BY customer_id
            """.trimIndent(),
            arrayOf(yearMonth)
        ).use { c ->
            while (c.moveToNext()) mlByCustomer[c.getLong(0)] = c.getLong(1)
        }

        val linesByCustomer = mutableMapOf<Long, MutableList<SettlementCalculator.LedgerLine>>()
        readableDatabase.rawQuery(
            "SELECT customer_id, entry_type, approval_status, amount_tsh FROM payments WHERE month_key = ?",
            arrayOf(yearMonth)
        ).use { c ->
            while (c.moveToNext()) {
                val cid = c.getLong(0)
                val line = SettlementCalculator.LedgerLine(
                    SettlementCalculator.EntryType.fromCode(c.getString(1)),
                    SettlementCalculator.ApprovalStatus.fromCode(c.getString(2)),
                    c.getLong(3)
                )
                linesByCustomer.getOrPut(cid) { mutableListOf() }.add(line)
            }
        }

        return allCustomers.map { customer ->
            SettlementCalculator.calculateFarmerSettlement(
                customerId = customer.id,
                customerName = customer.name,
                cardNumber = customer.card,
                totalMillilitres = mlByCustomer[customer.id] ?: 0L,
                pricePerLitreTsh = price,
                ledgerLines = linesByCustomer[customer.id].orEmpty()
            )
        }
    }

    fun farmerSettlement(customerId: Long, yearMonth: String, defaultPriceTsh: Long): SettlementCalculator.FarmerSettlement? =
        monthlySettlements(yearMonth, defaultPriceTsh).firstOrNull { it.customerId == customerId }

    fun recordLedgerEntry(
        customerId: Long,
        monthKey: String,
        amountTsh: Long,
        entryType: SettlementCalculator.EntryType,
        approvalStatus: SettlementCalculator.ApprovalStatus,
        paymentMethod: String,
        referenceCode: String,
        notes: String,
        idempotencyKey: String
    ): Long {
        if (idempotencyKey.isNotBlank()) {
            readableDatabase.rawQuery(
                "SELECT id FROM payments WHERE idempotency_key = ? LIMIT 1",
                arrayOf(idempotencyKey)
            ).use { c ->
                if (c.moveToFirst()) return c.getLong(0)
            }
        }
        val db = writableDatabase
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            val id = db.insertOrThrow("payments", null, ContentValues().apply {
                put("customer_id", customerId)
                put("month_key", monthKey)
                put("amount_tsh", amountTsh)
                put("status", entryType.code)
                put("entry_type", entryType.code)
                put("approval_status", approvalStatus.code)
                put("payment_method", paymentMethod.ifBlank { "CASH" })
                put("reference_code", referenceCode.trim())
                put("notes", notes.trim())
                put("created_at", now)
                put("idempotency_key", idempotencyKey)
            })
            db.setTransactionSuccessful()
            return id
        } finally {
            db.endTransaction()
        }
    }

    fun approveDeduction(paymentId: Long) {
        writableDatabase.update(
            "payments",
            ContentValues().apply { put("approval_status", SettlementCalculator.ApprovalStatus.APPROVED.code) },
            "id = ? AND entry_type = 'DEDUCTION'",
            arrayOf(paymentId.toString())
        )
    }

    fun payments(monthKey: String = ""): List<PaymentItem> {
        val where = if (monthKey.isNotBlank()) "WHERE p.month_key = ?" else ""
        val args = if (monthKey.isNotBlank()) arrayOf(monthKey) else emptyArray()
        val list = mutableListOf<PaymentItem>()
        readableDatabase.rawQuery(
            """
            SELECT p.id, p.customer_id, c.name, c.card, p.month_key, p.amount_tsh,
                   p.entry_type, p.approval_status, p.payment_method, p.reference_code, p.notes, p.created_at
            FROM payments p
            JOIN customers c ON c.id = p.customer_id
            $where
            ORDER BY p.created_at DESC, p.id DESC
            """.trimIndent(),
            args
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    PaymentItem(
                        c.getLong(0), c.getLong(1), c.getString(2), c.getString(3),
                        c.getString(4), c.getLong(5), c.getString(6), c.getString(7),
                        c.getString(8), c.getString(9), c.getString(10), c.getLong(11)
                    )
                )
            }
        }
        return list
    }

    fun recordBackupEvent(backupType: String, status: String, recordCount: Int, byteSize: Long, note: String) {
        writableDatabase.insert("backup_history", null, ContentValues().apply {
            put("backup_type", backupType)
            put("status", status)
            put("record_count", recordCount)
            put("byte_size", byteSize)
            put("note", note)
            put("created_at", System.currentTimeMillis())
        })
    }

    fun notifications(): List<NotificationItem> {
        val list = mutableListOf<NotificationItem>()
        readableDatabase.rawQuery(
            "SELECT id, title, message, category, related_type, related_id, is_read, created_at FROM notifications ORDER BY created_at DESC, id DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    NotificationItem(
                        c.getLong(0), c.getString(1), c.getString(2), c.getString(3),
                        c.getString(4), c.getLong(5), c.getInt(6) == 1, c.getLong(7)
                    )
                )
            }
        }
        return list
    }

    fun notificationById(id: Long): NotificationItem? = notifications().firstOrNull { it.id == id }

    fun markNotificationRead(id: Long) {
        writableDatabase.update("notifications", ContentValues().apply { put("is_read", 1) }, "id = ?", arrayOf(id.toString()))
    }

    fun unreadNotificationCount(): Int =
        readableDatabase.rawQuery("SELECT COUNT(*) FROM notifications WHERE is_read = 0", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }

    companion object {
        fun todayString(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)
        fun currentYearMonth(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Calendar.getInstance().time)
        fun generateReference(): String = "SY-" + UUID.randomUUID().toString().substring(0, 8).uppercase(Locale.US)
        fun formatMl(ml: Long): String = MilkCalculator.formatMillilitresAsLitres(ml)
    }
}
