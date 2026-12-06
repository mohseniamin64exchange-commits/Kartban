package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.IranianBankHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPersonAndCardDialog(
    initialPersonName: String = "",
    onDismiss: () -> Unit,
    onSubmit: (
        personName: String,
        personKind: String,
        personNotes: String,
        bankName: String,
        bankType: String,
        cardNumber: String,
        accountNumber: String,
        iban: String,
        cardKind: String,
        cardNotes: String,
        isDefault: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var personName by remember { mutableStateOf(initialPersonName) }
    var personKind by remember { mutableStateOf("man") } // man, woman, store, company
    var personNotes by remember { mutableStateOf("") }
    var selectedBank by remember { mutableStateOf(IranianBankHelper.defaultBanks.first()) }
    var bankDropdownExpanded by remember { mutableStateOf(false) }

    var cardNumber by remember { mutableStateOf("") }
    var accountNumber by remember { mutableStateOf("") }
    var ibanDigits by remember { mutableStateOf("") }
    val iban = "IR$ibanDigits"
    var cardKind by remember { mutableStateOf("customer") } // customer or personal

    var cardNotes by remember { mutableStateOf("") }
    var isDefault by remember { mutableStateOf(false) }

    // Auto-detect bank when card number reaches 6 digits
    LaunchedEffect(cardNumber) {
        val digits = IranianBankHelper.normalizeCardNumber(cardNumber)
        if (digits.length >= 6) {
            val detected = IranianBankHelper.detectBankByCardNumber(digits)
            if (detected != null) {
                selectedBank = detected
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .testTag("add_card_bottom_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Gradient Header Matching Theme Palette
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "افزودن شخص و کارت جدید",
                            modifier = Modifier.align(Alignment.Center),
                            textAlign = TextAlign.Center,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.align(Alignment.CenterStart).size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "بازگشت",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            val navyFieldColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                focusedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.04f),
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                focusedLabelColor = MaterialTheme.colorScheme.primary
            )

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Person Name Input
                item {
                    OutlinedTextField(
                        value = personName,
                        onValueChange = { personName = it },
                        label = { Text("نام و نام خانوادگی / نام شرکت") },
                        placeholder = { Text("مثلاً علی رضایی یا فروشگاه آفتاب") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = Color(0xFF164D98)) },
                        colors = navyFieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_person_name_input"),
                        singleLine = true
                    )
                }

                // 2. Person Kind Selection Chips (Man, Woman, Store, Company)
                item {
                    Text(
                        text = "نوع مخاطب:",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "man" to ("مرد" to "👨"),
                            "woman" to ("زن" to "👩"),
                            "store" to ("فروشگاه" to "🏪"),
                            "company" to ("شرکت" to "🏢")
                        ).forEach { (key, pair) ->
                            val isSelected = personKind == key
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) Color(0xFF164D98) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) Color(0xFF164D98) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { personKind = key }
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = pair.second, fontSize = 13.sp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = pair.first,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = personNotes,
                        onValueChange = { personNotes = it },
                        label = { Text("یادداشت مخاطب (اختیاری)", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                        placeholder = { Text("مثلاً دوست، همکار شرکت، فروشنده...", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center),
                        colors = navyFieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("add_person_notes_input"),
                        singleLine = true
                    )
                }

                // 3. Bank Picker Dropdown
                item {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = selectedBank.name,
                            onValueChange = {},
                            readOnly = true,
                            label = {
                                Text(
                                    "انتخاب بانک",
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center
                                )
                            },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center),
                            leadingIcon = {
                                Box(modifier = Modifier.padding(start = 8.dp)) {
                                    RectangularBankLogo(bankTypeKey = selectedBank.typeKey)
                                }
                            },
                            trailingIcon = {
                                IconButton(onClick = { bankDropdownExpanded = true }) {
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = "Select Bank", tint = Color(0xFF164D98))
                                }
                            },
                            colors = navyFieldColors,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { bankDropdownExpanded = true },
                            singleLine = true
                        )

                        DropdownMenu(
                            expanded = bankDropdownExpanded,
                            onDismissRequest = { bankDropdownExpanded = false },
                            modifier = Modifier.fillMaxWidth(0.85f)
                        ) {
                            IranianBankHelper.defaultBanks.forEach { bank ->
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            RectangularBankLogo(bankTypeKey = bank.typeKey)
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(text = bank.name, fontWeight = FontWeight.Medium)
                                        }
                                    },
                                    onClick = {
                                        selectedBank = bank
                                        bankDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // 4. Card Number
                val normalizedCard = IranianBankHelper.normalizeCardNumber(cardNumber)
                val cardValidation = IranianBankHelper.validateCardNumber(normalizedCard)
                val isCardLength16 = normalizedCard.length == 16
                val isCardInvalid = isCardLength16 && !cardValidation.isValid

                val cleanIban = IranianBankHelper.normalizeIban(iban)
                val isIbanTyped = cleanIban.isNotEmpty() && cleanIban != "IR"
                val ibanValidation = IranianBankHelper.validateIban(cleanIban, isOptional = true)
                val isIbanInvalid = isIbanTyped && cleanIban.length == 26 && !ibanValidation.isValid

                item {
                    OutlinedTextField(
                        value = cardNumber,
                        onValueChange = { input ->
                            val clean = IranianBankHelper.normalizeCardNumber(input).take(16)
                            cardNumber = clean
                            if (clean.length >= 6) {
                                val detected = IranianBankHelper.detectBankByCardNumber(clean)
                                if (detected != null) {
                                    selectedBank = detected
                                }
                            }
                        },
                        label = { Text("شماره ۱۶ رقمی کارت *", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                        placeholder = { Text("۶۱۰۴ ۳۳۷۸ ۹۰۱۲ ۳۴۵۶", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                        colors = navyFieldColors,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            textAlign = TextAlign.Center,
                            textDirection = TextDirection.Ltr
                        ),
                        isError = isCardInvalid,
                        supportingText = {
                            if (isCardInvalid) {
                                Text("شماره کارت معتبر نیست", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                            } else if (normalizedCard.length in 1..15) {
                                Text("${normalizedCard.length} از ۱۶ رقم وارد شده", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_card_number_input"),
                        singleLine = true
                    )
                }

                // 5. Account Number
                item {
                    OutlinedTextField(
                        value = accountNumber,
                        onValueChange = { accountNumber = IranianBankHelper.normalizeDigits(it) },
                        label = { Text("شماره حساب (اختیاری)", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                        placeholder = { Text("۱۲۳۴۵۶۷۸۹", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                        colors = navyFieldColors,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            textAlign = TextAlign.Center,
                            textDirection = TextDirection.Ltr
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                // 6. IBAN
                item {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = ibanDigits,
                            onValueChange = { input ->
                                ibanDigits = IranianBankHelper.normalizeDigits(input).take(24)
                            },
                            label = {
                                Text("شماره شبا (اختیاری)", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                            },
                            prefix = { Text("IR") },
                            placeholder = { Text("120170000000123456789001", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                            colors = navyFieldColors,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                textAlign = TextAlign.Center,
                                textDirection = TextDirection.Ltr
                            ),
                            isError = isIbanInvalid,
                            supportingText = {
                                if (isIbanInvalid) {
                                    Text("شماره شبا معتبر نیست", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                                } else if (isIbanTyped && cleanIban.length < 26) {
                                    Text("${cleanIban.length} از ۲۶ نویسه وارد شده", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = cardNotes,
                        onValueChange = { cardNotes = it },
                        label = { Text("یادداشت کارت (اختیاری)", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                        placeholder = { Text("مثلاً حساب حقوق، پس‌انداز، کارت خرید...", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center),
                        colors = navyFieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("add_card_notes_input"),
                        singleLine = true
                    )
                }

                // 7. Card Type Cards ("مشتری / مخاطب" vs "کارت شخصی")
                item {
                    Text(
                        text = "نوع کارت:",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Customer Card Choice
                        val isCustomer = cardKind == "customer"
                        val selectedCardColor = MaterialTheme.colorScheme.primary
                        val unselectedCardColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isCustomer) selectedCardColor.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                width = if (isCustomer) 1.5.dp else 1.dp,
                                color = if (isCustomer) selectedCardColor else unselectedCardColor
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(88.dp)
                                .clickable {
                                    cardKind = "customer"
                                }
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.People,
                                        contentDescription = null,
                                        tint = if (isCustomer) selectedCardColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "کارت مخاطب",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCustomer) selectedCardColor else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text("برای کارت دیگران", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        // Personal Card Choice
                        val isPersonal = cardKind == "personal"
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isPersonal) selectedCardColor.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                width = if (isPersonal) 1.5.dp else 1.dp,
                                color = if (isPersonal) selectedCardColor else unselectedCardColor
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(88.dp)
                                .clickable { cardKind = "personal" }
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = if (isPersonal) selectedCardColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "کارت شخصی",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPersonal) selectedCardColor else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text("برای کارت‌های خودت", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { isDefault = !isDefault }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isDefault,
                            onCheckedChange = { isDefault = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = Color(0xFFD97706)
                            ),
                            modifier = Modifier.testTag("add_card_default_checkbox")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = if (isDefault) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = null,
                            tint = if (isDefault) Color(0xFFD97706) else Color.Gray,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "تنظیم به عنوان کارت پیش‌فرض این شخص",
                            fontSize = 13.sp,
                            fontWeight = if (isDefault) FontWeight.Bold else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // 10. Submit & Cancel Buttons (Equal Size)
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Save Button (Navy Background)
                        val canSave = personName.isNotBlank() && cardValidation.isValid && ibanValidation.isValid
                        Button(
                            onClick = {
                                val normalizedNumber = IranianBankHelper.normalizeCardNumber(cardNumber)
                                val cardVal = IranianBankHelper.validateCardNumber(normalizedNumber)
                                val ibanVal = IranianBankHelper.validateIban(iban, isOptional = true)
                                if (personName.isNotBlank() && cardVal.isValid && ibanVal.isValid) {
                                    onSubmit(
                                        personName,
                                        personKind,
                                        personNotes,
                                        selectedBank.name,
                                        selectedBank.typeKey,
                                        normalizedNumber,
                                        accountNumber,
                                        iban,
                                        cardKind,
                                        cardNotes,
                                        isDefault
                                    )
                                    onDismiss()
                                }
                            },
                            enabled = canSave,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF0A347A),
                                contentColor = Color.White,
                                disabledContainerColor = Color(0xFF0A347A).copy(alpha = 0.4f),
                                disabledContentColor = Color.White.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_person_card_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("ذخیره کارت", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }

                        // Cancel Button (Red Background)
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFDC2626),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("cancel_person_card_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("انصراف", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
