package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.BackupEncryption
import com.example.data.BackupHelper
import com.example.data.BackupParseResult
import com.example.data.BackupPayload
import com.example.data.BankCardEntity
import com.example.data.CardGroupFilter
import com.example.data.IranianBankHelper
import com.example.data.KartFilterAndSortHelper
import com.example.data.KartYarRepository
import com.example.data.PersonEntity
import com.example.data.PersonSortOption
import com.example.data.PersonWithCards
import com.example.data.QrImportResult
import com.example.data.QrParseResult
import com.example.data.QrPayload
import com.example.data.QrTransferHelper
import com.example.data.RestoreResult
import com.example.data.AppTheme
import com.example.data.SettingsRepository
import com.example.data.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

sealed class UiToastEvent {
    data class Show(val message: String) : UiToastEvent()
}

sealed class AppScreen {
    data object Home : AppScreen()
    data class PersonCards(val personId: Int) : AppScreen()
    data object Settings : AppScreen()
}

class KartYarViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: KartYarRepository
    private val settingsRepository = SettingsRepository(application)

    val userSettings: StateFlow<UserSettings> = settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserSettings()
    )

    val currentScreen = MutableStateFlow<AppScreen>(AppScreen.Home)
    val searchQuery = MutableStateFlow("")
    val isDarkMode = MutableStateFlow(false)
    val selectedPersonId = MutableStateFlow<Int?>(null)
    val selectedPersonIds = MutableStateFlow<Set<Int>>(emptySet())
    val selectedCardIds = MutableStateFlow<Set<Int>>(emptySet())
    val sortOption = MutableStateFlow(PersonSortOption.PINNED_FIRST)
    val groupFilter = MutableStateFlow(CardGroupFilter.ALL)

    private var isSettingsInitialized = false

    private val _toastEvent = MutableStateFlow<UiToastEvent?>(null)
    val toastEvent: StateFlow<UiToastEvent?> = _toastEvent

    val totalPersonCount: StateFlow<Int>
    val totalCardCount: StateFlow<Int>

    init {
        val database = AppDatabase.getDatabase(application)
        repository = KartYarRepository(database.kartYarDao(), database)

        totalPersonCount = repository.totalPersonCount.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

        totalCardCount = repository.totalCardCount.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                if (!isSettingsInitialized) {
                    isSettingsInitialized = true
                    sortOption.value = settings.defaultSortOption
                    groupFilter.value = settings.defaultGroupFilter
                }
                when (settings.appTheme) {
                    AppTheme.DARK -> isDarkMode.value = true
                    AppTheme.LIGHT -> isDarkMode.value = false
                    AppTheme.SYSTEM -> {}
                }
            }
        }
    }

    val personsWithCards: StateFlow<List<PersonWithCards>> = combine(
        repository.allPersonsWithCards,
        searchQuery,
        sortOption,
        groupFilter,
        userSettings
    ) { list, query, sort, group, settings ->
        KartFilterAndSortHelper.filterAndSort(
            list = list,
            query = query,
            sortOption = sort,
            groupFilter = group,
            forceDefaultCardTop = settings.forceDefaultCardTop
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun setSortOption(option: PersonSortOption) {
        sortOption.value = option
    }

    fun setGroupFilter(filter: CardGroupFilter) {
        groupFilter.value = filter
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun toggleDarkMode(currentlyDark: Boolean = isDarkMode.value) {
        val newDark = !currentlyDark
        isDarkMode.value = newDark
        val targetTheme = if (newDark) AppTheme.DARK else AppTheme.LIGHT
        viewModelScope.launch {
            settingsRepository.setAppTheme(targetTheme)
        }
        showToast(if (newDark) "حالت تاریک فعال شد" else "حالت روشن فعال شد")
    }

    fun selectPerson(personId: Int?) {
        selectedPersonId.value = personId
        if (personId != null) {
            currentScreen.value = AppScreen.PersonCards(personId)
        } else {
            currentScreen.value = AppScreen.Home
        }
    }

    fun navigateToHome() {
        selectedPersonId.value = null
        currentScreen.value = AppScreen.Home
    }

    fun navigateToPersonCards(personId: Int) {
        selectedPersonId.value = personId
        currentScreen.value = AppScreen.PersonCards(personId)
    }

    fun navigateToSettings() {
        currentScreen.value = AppScreen.Settings
    }

    fun updateAppTheme(theme: AppTheme) {
        when (theme) {
            AppTheme.DARK -> isDarkMode.value = true
            AppTheme.LIGHT -> isDarkMode.value = false
            AppTheme.SYSTEM -> {}
        }
        viewModelScope.launch {
            settingsRepository.setAppTheme(theme)
        }
    }

    fun updateDefaultSortOption(option: PersonSortOption) {
        viewModelScope.launch {
            settingsRepository.setDefaultSortOption(option)
            setSortOption(option)
        }
    }

    fun updateDefaultGroupFilter(filter: CardGroupFilter) {
        viewModelScope.launch {
            settingsRepository.setDefaultGroupFilter(filter)
            setGroupFilter(filter)
        }
    }

    fun updateShowNotesInList(show: Boolean) {
        viewModelScope.launch {
            settingsRepository.setShowNotesInList(show)
        }
    }

    fun updateForceDefaultCardTop(force: Boolean) {
        viewModelScope.launch {
            settingsRepository.setForceDefaultCardTop(force)
        }
    }

    fun resetAllCardAppearances() {
        viewModelScope.launch {
            repository.resetAllCardAppearances()
            showToast("ظاهر تمامی کارت‌ها به حالت پیش‌فرض بانک بازنشانی شد")
        }
    }

    fun addPersonAndCard(
        personName: String,
        personKind: String,
        personNotes: String = "",
        bankName: String,
        bankType: String,
        cardNumber: String,
        accountNumber: String,
        iban: String,
        cardKind: String,
        cardNotes: String = "",
        isDefault: Boolean = false
    ) {
        viewModelScope.launch {
            val cardValidation = IranianBankHelper.validateCardNumber(cardNumber)
            if (!cardValidation.isValid) {
                showToast(cardValidation.errorMessage ?: "شماره کارت معتبر نیست")
                return@launch
            }

            val ibanValidation = IranianBankHelper.validateIban(iban, isOptional = true)
            if (!ibanValidation.isValid) {
                showToast(ibanValidation.errorMessage ?: "شماره شبا معتبر نیست")
                return@launch
            }

            val normalizedCard = IranianBankHelper.normalizeCardNumber(cardNumber)
            val existingCard = repository.findCardByNumber(normalizedCard)
            if (existingCard != null) {
                val owner = repository.getPersonById(existingCard.personId)
                val ownerName = owner?.name ?: "مخاطب دیگری"
                showToast("این شماره کارت قبلاً برای «$ownerName» ثبت شده است و نمی‌تواند تکراری باشد.")
                return@launch
            }

            // Find existing person with same name or create new
            val existing = personsWithCards.value.firstOrNull {
                it.person.name.trim().equals(personName.trim(), ignoreCase = true)
            }

            val personId = if (existing != null) {
                if (personNotes.isNotBlank() && existing.person.notes != personNotes) {
                    repository.updatePerson(existing.person.copy(notes = personNotes))
                }
                existing.person.id
            } else {
                val newPerson = PersonEntity(
                    name = personName.trim(),
                    kind = personKind,
                    notes = personNotes.trim()
                )
                repository.insertPerson(newPerson).toInt()
            }

            if (isDefault) {
                repository.clearDefaultCardsForPerson(personId)
            }


            val card = BankCardEntity(
                personId = personId,
                bankName = bankName,
                bankType = bankType,
                cardNumber = normalizedCard,
                accountNumber = IranianBankHelper.normalizeDigits(accountNumber),
                iban = IranianBankHelper.normalizeIban(iban),
                cardKind = cardKind,
                isDefault = isDefault,
                notes = cardNotes.trim()
            )

            repository.insertCard(card)
            showToast("کارت با موفقیت برای $personName ذخیره شد")
        }
    }

    fun addCardToCurrentPerson(
        personId: Int,
        bankName: String,
        bankType: String,
        cardNumber: String,
        accountNumber: String,
        iban: String,
        cardKind: String,
        cardNotes: String = "",
        isDefault: Boolean = false
    ) {
        viewModelScope.launch {
            val cardValidation = IranianBankHelper.validateCardNumber(cardNumber)
            if (!cardValidation.isValid) {
                showToast(cardValidation.errorMessage ?: "شماره کارت معتبر نیست")
                return@launch
            }

            val ibanValidation = IranianBankHelper.validateIban(iban, isOptional = true)
            if (!ibanValidation.isValid) {
                showToast(ibanValidation.errorMessage ?: "شماره شبا معتبر نیست")
                return@launch
            }

            val normalizedCard = IranianBankHelper.normalizeCardNumber(cardNumber)
            val existingCard = repository.findCardByNumber(normalizedCard)
            if (existingCard != null) {
                val owner = repository.getPersonById(existingCard.personId)
                val ownerName = owner?.name ?: "مخاطب دیگری"
                showToast("این شماره کارت قبلاً برای «$ownerName» ثبت شده است و نمی‌تواند تکراری باشد.")
                return@launch
            }

            if (isDefault) {
                repository.clearDefaultCardsForPerson(personId)
            }


            val card = BankCardEntity(
                personId = personId,
                bankName = bankName,
                bankType = bankType,
                cardNumber = normalizedCard,
                accountNumber = IranianBankHelper.normalizeDigits(accountNumber),
                iban = IranianBankHelper.normalizeIban(iban),
                cardKind = cardKind,
                isDefault = isDefault,
                notes = cardNotes.trim()
            )

            repository.insertCard(card)
            showToast("کارت جدید اضافه شد")
        }
    }

    fun updatePerson(person: PersonEntity) {
        viewModelScope.launch {
            repository.updatePerson(person)
            showToast("مشخصات مخاطب به‌روزرسانی شد")
        }
    }

    fun updateCard(card: BankCardEntity) {
        viewModelScope.launch {
            val cardValidation = IranianBankHelper.validateCardNumber(card.cardNumber)
            if (!cardValidation.isValid) {
                showToast(cardValidation.errorMessage ?: "شماره کارت معتبر نیست")
                return@launch
            }

            val ibanValidation = IranianBankHelper.validateIban(card.iban, isOptional = true)
            if (!ibanValidation.isValid) {
                showToast(ibanValidation.errorMessage ?: "شماره شبا معتبر نیست")
                return@launch
            }

            val normalizedCard = IranianBankHelper.normalizeCardNumber(card.cardNumber)
            val existingCard = repository.findCardByNumber(normalizedCard)
            if (existingCard != null && existingCard.id != card.id) {
                val owner = repository.getPersonById(existingCard.personId)
                val ownerName = owner?.name ?: "مخاطب دیگری"
                showToast("این شماره کارت قبلاً برای «$ownerName» ثبت شده است.")
                return@launch
            }

            if (card.isDefault) {
                repository.clearDefaultCardsForPerson(card.personId)
            }


            val updated = card.copy(
                cardNumber = normalizedCard,
                accountNumber = IranianBankHelper.normalizeDigits(card.accountNumber),
                iban = IranianBankHelper.normalizeIban(card.iban),
                notes = card.notes.trim()
            )

            repository.updateCard(updated)
            showToast("کارت با موفقیت ویرایش شد")
        }
    }

    fun setDefaultCard(personId: Int, cardId: Int) {
        viewModelScope.launch {
            repository.setDefaultCard(personId, cardId)
            showToast("کارت پیش‌فرض با موفقیت تغییر یافت")
        }
    }

    fun togglePersonPinned(person: PersonEntity) {
        viewModelScope.launch {
            val newPinned = !person.isPinned
            repository.setPersonPinned(person.id, newPinned)
            showToast(if (newPinned) "مخاطب سنجاق شد" else "سنجاق مخاطب برداشته شد")
        }
    }

    fun toggleCardPinned(card: BankCardEntity) {
        viewModelScope.launch {
            val newPinned = !card.isPinned
            repository.setCardPinned(card.id, newPinned)
            showToast(if (newPinned) "کارت سنجاق شد" else "سنجاق کارت برداشته شد")
        }
    }

    fun moveCardUp(personId: Int, cardId: Int) {
        viewModelScope.launch {
            val personWithCards = repository.getPersonWithCardsById(personId).first() ?: return@launch
            val sorted = KartFilterAndSortHelper.sortCards(personWithCards.cards).toMutableList()
            val index = sorted.indexOfFirst { it.id == cardId }
            if (index > 0) {
                val current = sorted[index]
                val prev = sorted[index - 1]
                sorted.forEachIndexed { i, c ->
                    if (c.orderIndex != i) {
                        repository.updateCardOrderIndex(c.id, i)
                    }
                }
                repository.swapCardOrders(current.id, index, prev.id, index - 1)
                showToast("ترتیب کارت تغییر یافت")
            }
        }
    }

    fun moveCardDown(personId: Int, cardId: Int) {
        viewModelScope.launch {
            val personWithCards = repository.getPersonWithCardsById(personId).first() ?: return@launch
            val sorted = KartFilterAndSortHelper.sortCards(personWithCards.cards).toMutableList()
            val index = sorted.indexOfFirst { it.id == cardId }
            if (index >= 0 && index < sorted.size - 1) {
                val current = sorted[index]
                val next = sorted[index + 1]
                sorted.forEachIndexed { i, c ->
                    if (c.orderIndex != i) {
                        repository.updateCardOrderIndex(c.id, i)
                    }
                }
                repository.swapCardOrders(current.id, index, next.id, index + 1)
                showToast("ترتیب کارت تغییر یافت")
            }
        }
    }

    fun deleteCard(card: BankCardEntity) {
        viewModelScope.launch {
            repository.deleteCard(card)
            showToast("کارت حذف شد")
        }
    }

    fun deletePerson(person: PersonEntity) {
        viewModelScope.launch {
            repository.deletePerson(person)
            showToast("مخاطب حذف شد")
        }
    }

    // Multi-Selection Methods
    fun togglePersonSelection(personId: Int) {
        val current = selectedPersonIds.value
        selectedPersonIds.value = if (current.contains(personId)) current - personId else current + personId
    }

    fun toggleCardSelection(cardId: Int) {
        val current = selectedCardIds.value
        selectedCardIds.value = if (current.contains(cardId)) current - cardId else current + cardId
    }

    fun selectAllPersons(ids: List<Int>) {
        selectedPersonIds.value = ids.toSet()
    }

    fun selectAllCards(ids: List<Int>) {
        selectedCardIds.value = ids.toSet()
    }

    fun clearPersonSelection() {
        selectedPersonIds.value = emptySet()
    }

    fun clearCardSelection() {
        selectedCardIds.value = emptySet()
    }

    fun deleteSelectedPersons(onSuccess: (() -> Unit)? = null) {
        val ids = selectedPersonIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val count = ids.size
            repository.deletePersonsByIds(ids)
            selectedPersonIds.value = emptySet()
            showToast("$count مخاطب حذف شد")
            onSuccess?.invoke()
        }
    }

    fun deleteSelectedCards(onSuccess: (() -> Unit)? = null) {
        val ids = selectedCardIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val count = ids.size
            repository.deleteCardsByIds(ids)
            selectedCardIds.value = emptySet()
            showToast("$count کارت حذف شد")
            onSuccess?.invoke()
        }
    }

    fun exportBackupToUri(
        context: Context,
        uri: android.net.Uri,
        password: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val json = BackupHelper.exportBackupJson(repository.allPersonsWithCards.first())
                    val data = BackupEncryption.encrypt(json, password)
                    requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).use {
                        it.write(data)
                    }
                }
                onResult(true, "پشتیبان رمزگذاری‌شده ذخیره شد")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onResult(false, "ذخیرهٔ فایل پشتیبان انجام نشد")
            }
        }
    }

    fun parseBackupFromUri(
        context: Context,
        uri: android.net.Uri,
        password: String,
        onResult: (BackupParseResult) -> Unit
    ) {
        viewModelScope.launch {
            val result = try {
                withContext(Dispatchers.IO) {
                    val file = requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                        val buffer = ByteArray(8192)
                        val bytes = java.io.ByteArrayOutputStream()
                        var count = input.read(buffer)
                        while (count != -1) {
                            require(bytes.size() + count <= BackupEncryption.MAX_FILE_SIZE)
                            bytes.write(buffer, 0, count)
                            count = input.read(buffer)
                        }
                        bytes.toString("UTF-8")
                    }
                    BackupHelper.parseBackupJson(BackupEncryption.decode(file, password))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                BackupParseResult.Error("فایل پشتیبان یا گذرواژه قابل خواندن نیست")
            }
            onResult(result)
        }
    }

    // Restore Backup Payload
    fun restoreBackupPayload(
        payload: BackupPayload,
        onResult: (RestoreResult) -> Unit
    ) {
        viewModelScope.launch {
            val res = BackupHelper.restoreBackup(repository, payload)
            var msg = "بازیابی پشتیبان انجام شد: ${res.addedPersons} مخاطب و ${res.addedCards} کارت اضافه شد"
            if (res.duplicateCards > 0) {
                msg += "، ${res.duplicateCards} کارت تکراری بود"
            }
            if (res.rejectedCards > 0) {
                msg += "، ${res.rejectedCards} کارت نامعتبر رد شد"
            }
            showToast(msg)
            onResult(res)
        }
    }

    // QR Code Methods
    fun parseQrString(qrString: String): QrParseResult {
        return QrTransferHelper.parseQrString(qrString)
    }

    fun importQrPayload(
        payload: QrPayload,
        onResult: (QrImportResult) -> Unit
    ) {
        viewModelScope.launch {
            val res = QrTransferHelper.importQrPayload(repository, payload)
            if (res.addedCards == 0 && res.duplicateCards > 0) {
                showToast("اطلاعات جدیدی برای افزودن وجود ندارد")
            } else {
                var msg = "${res.addedCards} کارت اضافه شد"
                if (res.duplicateCards > 0) {
                    msg += "، ${res.duplicateCards} کارت تکراری بود"
                }
                if (res.rejectedCards > 0) {
                    msg += "، ${res.rejectedCards} کارت نامعتبر بود"
                }
                showToast(msg)
            }
            onResult(res)
        }
    }

    fun copyToClipboard(label: String, text: String, toastMessage: String) {
        val clipboard = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, text)
        if (text.isNotEmpty()) {
            clip.description.extras = android.os.PersistableBundle().apply {
                putBoolean("android.content.extra.IS_SENSITIVE", true)
            }
            clipboard.setPrimaryClip(clip)
        }
        showToast(toastMessage)
    }

    private fun showToast(message: String) {
        _toastEvent.value = UiToastEvent.Show(message)
    }

    fun clearToast() {
        _toastEvent.value = null
    }

}

