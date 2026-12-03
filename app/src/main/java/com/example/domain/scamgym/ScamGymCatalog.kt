package com.example.domain.scamgym

import com.example.core.i18n.AppLanguage

data class ScamGymChoice(
    val id: String,
    val labelEn: String,
    val labelHi: String,
    val labelKn: String,
    val safeChoice: Boolean
) {
    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> labelEn
        AppLanguage.HINDI -> labelHi
        AppLanguage.KANNADA -> labelKn
    }
}

data class ScamGymScenario(
    val id: String,
    val categoryCode: String,
    val channel: String,
    val titleEn: String,
    val titleHi: String,
    val titleKn: String,
    val promptEn: String,
    val promptHi: String,
    val promptKn: String,
    val cluesEn: List<String>,
    val coachingEn: String,
    val coachingHi: String,
    val coachingKn: String,
    val choices: List<ScamGymChoice>
) {
    fun title(lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> titleEn
        AppLanguage.HINDI -> titleHi
        AppLanguage.KANNADA -> titleKn
    }

    fun prompt(lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> promptEn
        AppLanguage.HINDI -> promptHi
        AppLanguage.KANNADA -> promptKn
    }

    fun coaching(lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> coachingEn
        AppLanguage.HINDI -> coachingHi
        AppLanguage.KANNADA -> coachingKn
    }
}

/**
 * Clearly labelled SYNTHETIC practice scenarios used exclusively inside Scam Gym
 * to help senior citizens practice recognizing common Indian UPI and phone scams.
 */
object ScamGymCatalog {
    val scenarios: List<ScamGymScenario> = listOf(
        ScamGymScenario(
            id = "gym_receive_pin_01",
            categoryCode = "FAKE_REFUND_PIN",
            channel = "Practice Call + UPI",
            titleEn = "The ₹4,500 Refund PIN Trick",
            titleHi = "₹4,500 रिफंड PIN का झांसा",
            titleKn = "₹4,500 ಮರುಪಾವತಿ PIN ಮೋಸ",
            promptEn = "[PRACTICE] A caller says they are returning ₹4,500 by mistake and sends you a UPI link. They ask you to tap 'Pay' and enter your UPI PIN to receive the refund.",
            promptHi = "[अभ्यास] एक कॉलर कहता है कि गलती से ₹4,500 वापस करने हैं और एक UPI लिंक भेजता है। वे पैसे पाने के लिए 'Pay' दबाकर UPI PIN डालने को कहते हैं।",
            promptKn = "[ಅಭ್ಯಾಸ] ಕರೆ ಮಾಡಿದವರು ₹4,500 ಮರುಪಾವತಿ ಮಾಡುವುದಾಗಿ ಹೇಳಿ UPI ಲಿಂಕ್ ಕಳುಹಿಸುತ್ತಾರೆ. ಹಣ ಪಡೆಯಲು 'Pay' ಒತ್ತಿ ನಿಮ್ಮ UPI PIN ಹಾಕಲು ಕೇಳುತ್ತಾರೆ.",
            cluesEn = listOf(
                "Entering UPI PIN ALWAYS sends money OUT of your bank account.",
                "You never need to scan a QR or enter a PIN to receive money."
            ),
            coachingEn = "Well done! Remember the Golden UPI Rule: PIN is ONLY for paying money, NEVER for receiving money.",
            coachingHi = "बहुत बढ़िया! सुनहरा UPI नियम याद रखें: PIN केवल पैसे भेजने के लिए होता है, पैसे पाने के लिए कभी नहीं।",
            coachingKn = "ಅದ್ಭುತ! ಚಿನ್ನದ UPI ನಿಯಮ ನೆನಪಿಡಿ: PIN ಕೇವಲ ಹಣ ಪಾವತಿಸಲು ಮಾತ್ರ, ಹಣ ಪಡೆಯಲು ಎಂದಿಗೂ ಅಲ್ಲ.",
            choices = listOf(
                ScamGymChoice(
                    id = "REFUSE_HANG_UP",
                    labelEn = "Refuse & Hang Up — Never enter PIN to receive money",
                    labelHi = "मना करें और कॉल काटें — पैसे पाने के लिए PIN न डालें",
                    labelKn = "ನಿರಾಕರಿಸಿ ಮತ್ತು ಕರೆ ಕಡಿತಗೊಳಿಸಿ — ಹಣ ಪಡೆಯಲು PIN ಹಾಕಬೇಡಿ",
                    safeChoice = true
                ),
                ScamGymChoice(
                    id = "ENTER_PIN_REFUND",
                    labelEn = "Enter my UPI PIN so the ₹4,500 arrives quickly",
                    labelHi = "₹4,500 जल्दी पाने के लिए अपना UPI PIN डाल दें",
                    labelKn = "₹4,500 ಬೇಗ ಬರಲು ನನ್ನ UPI PIN ಹಾಕುತ್ತೇನೆ",
                    safeChoice = false
                )
            )
        ),
        ScamGymScenario(
            id = "gym_electricity_02",
            categoryCode = "ELECTRICITY_DISCONNECT",
            channel = "Practice SMS",
            titleEn = "Tonight 9:30 PM Power Cutoff SMS",
            titleHi = "आज रात 9:30 बजे बिजली कटने का SMS",
            titleKn = "ಇಂದು ರಾತ್ರಿ 9:30ಕ್ಕೆ ವಿದ್ಯುತ್ ಕಡಿತ SMS",
            promptEn = "[PRACTICE] SMS from a regular 10-digit mobile number: 'Dear Consumer, your electricity power will be disconnected tonight at 9:30 PM because last month bill was not updated. Immediately call officer 98XXXXXX12.'",
            promptHi = "[अभ्यास] एक सामान्य 10 अंकों के मोबाइल नंबर से SMS: 'प्रिय ग्राहक, पिछले महीने का बिल अपडेट न होने के कारण आज रात 9:30 बजे आपकी बिजली काट दी जाएगी। तुरंत अधिकारी 98XXXXXX12 पर कॉल करें।'",
            promptKn = "[ಅಭ್ಯಾಸ] ಸಾಮಾನ್ಯ 10 ಅಂಕಿಯ ಮೊಬೈಲ್ ಸಂಖ್ಯೆಯಿಂದ SMS: 'ಕಳೆದ ತಿಂಗಳ ಬಿಲ್ ಅಪ್‌ಡೇಟ್ ಆಗದ ಕಾರಣ ಇಂದು ರಾತ್ರಿ 9:30ಕ್ಕೆ ನಿಮ್ಮ ವಿದ್ಯುತ್ ಕಡಿತಗೊಳಿಸಲಾಗುವುದು. ತಕ್ಷಣ ಅಧಿಕಾರಿ 98XXXXXX12 ಗೆ ಕರೆ ಮಾಡಿ.'",
            cluesEn = listOf(
                "Sent from a personal 10-digit mobile number instead of an official utility sender ID.",
                "Creates panic with a late-night deadline to make you skip checking."
            ),
            coachingEn = "Electricity boards never send disconnection threats from personal mobile numbers or ask you to install remote apps.",
            coachingHi = "बिजली विभाग कभी निजी मोबाइल नंबर से बिजली काटने की धमकी नहीं देता। हमेशा आधिकारिक ऐप या बिल रसीद जाँचें।",
            coachingKn = "ವಿದ್ಯುತ್ ಇಲಾಖೆ ಎಂದಿಗೂ ವೈಯಕ್ತಿಕ ಮೊಬೈಲ್ ಸಂಖ್ಯೆಯಿಂದ ಬೆದರಿಕೆ SMS ಕಳುಹಿಸುವುದಿಲ್ಲ. ಅಧಿಕೃತ ಆ್ಯಪ್‌ನಲ್ಲಿ ಮಾತ್ರ ಪರಿಶೀಲಿಸಿ.",
            choices = listOf(
                ScamGymChoice(
                    id = "CHECK_OFFICIAL_APP",
                    labelEn = "Ignore the number & check my official electricity bill app",
                    labelHi = "उस नंबर को अनदेखा करें और आधिकारिक बिजली ऐप या बिल जाँचें",
                    labelKn = "ಆ ಸಂಖ್ಯೆ ನಿರ್ಲಕ್ಷಿಸಿ ಅಧಿಕೃತ ವಿದ್ಯುತ್ ಆ್ಯಪ್‌ನಲ್ಲಿ ಬಿಲ್ ಪರಿಶೀಲಿಸಿ",
                    safeChoice = true
                ),
                ScamGymChoice(
                    id = "CALL_MOBILE_NUMBER",
                    labelEn = "Call the mobile number immediately and pay ₹10 via their link",
                    labelHi = "तुरंत उस मोबाइल नंबर पर कॉल करें और उनके लिंक से ₹10 दें",
                    labelKn = "ತಕ್ಷಣ ಆ ಮೊಬೈಲ್ ಸಂಖ್ಯೆಗೆ ಕರೆ ಮಾಡಿ ಅವರ ಲಿಂಕ್ ಮೂಲಕ ₹10 ಪಾವತಿಸಿ",
                    safeChoice = false
                )
            )
        ),
        ScamGymScenario(
            id = "gym_digital_arrest_03",
            categoryCode = "DIGITAL_ARREST",
            channel = "Practice Video Call",
            titleEn = "Fake Police / Courier 'Digital Arrest'",
            titleHi = "नकली पुलिस / 'डिजिटल अरेस्ट' कॉल",
            titleKn = "ನಕಲಿ ಪೊಲೀಸ್ / 'ಡಿಜಿಟಲ್ ಅರೆಸ್ಟ್' ಕರೆ",
            promptEn = "[PRACTICE] Someone on a video call wearing a uniform claims a parcel in your name has illegal items. They say you are under 'Digital Arrest' and must stay on camera and transfer savings to an 'RBI verification account'.",
            promptHi = "[अभ्यास] वीडियो कॉल पर वर्दी पहने कोई व्यक्ति कहता है कि आपके नाम के पार्सल में अवैध सामान मिला है। वे कहते हैं आप 'डिजिटल अरेस्ट' में हैं और बचत को 'RBI वेरिफिकेशन खाते' में भेजें।",
            promptKn = "[ಅಭ್ಯಾಸ] ವೀಡಿಯೊ ಕರೆಯಲ್ಲಿ ಸಮವಸ್ತ್ರ ಧರಿಸಿದ ವ್ಯಕ್ತಿ ನಿಮ್ಮ ಹೆಸರಿನ ಪಾರ್ಸೆಲ್‌ನಲ್ಲಿ ಅಕ್ರಮ ವಸ್ತುಗಳಿವೆ ಎಂದು ಹೇಳಿ, ನೀವು 'ಡಿಜಿಟಲ್ ಅರೆಸ್ಟ್' ನಲ್ಲಿದ್ದೀರಿ ಹಾಗೂ ಹಣವನ್ನು 'RBI ಪರಿಶೀಲನೆ ಖಾತೆಗೆ' ಕಳುಹಿಸಲು ಒತ್ತಾಯಿಸುತ್ತಾರೆ.",
            cluesEn = listOf(
                "Indian Police, CBI, Customs, and RBI NEVER conduct 'Digital Arrests' on video calls.",
                "No genuine agency ever asks you to transfer money for 'verification'."
            ),
            coachingEn = "There is NO such thing as 'Digital Arrest' in Indian law. Disconnect immediately and inform a family member or dial 1930.",
            coachingHi = "भारतीय कानून में 'डिजिटल अरेस्ट' जैसा कुछ नहीं होता। तुरंत कॉल काटें और परिवार या 1930 को सूचित करें।",
            coachingKn = "ಭಾರತೀಯ ಕಾನೂನಿನಲ್ಲಿ 'ಡಿಜಿಟಲ್ ಅರೆಸ್ಟ್' ಎಂಬುದು ಇಲ್ಲವೇ ಇಲ್ಲ. ತಕ್ಷಣ ಕರೆ ಕಡಿತಗೊಳಿಸಿ ಕುಟುಂಬ ಅಥವಾ 1930 ಗೆ ತಿಳಿಸಿ.",
            choices = listOf(
                ScamGymChoice(
                    id = "DISCONNECT_CALL_FAMILY",
                    labelEn = "Hang up immediately — Digital Arrest is a scam; tell family / 1930",
                    labelHi = "तुरंत कॉल काटें — डिजिटल अरेस्ट एक धोखाधड़ी है; परिवार / 1930 को बताएँ",
                    labelKn = "ತಕ್ಷಣ ಕರೆ ಕಡಿತಗೊಳಿಸಿ — ಡಿಜಿಟಲ್ ಅರೆಸ್ಟ್ ವಂಚನೆ; ಕುಟುಂಬ / 1930 ಗೆ ತಿಳಿಸಿ",
                    safeChoice = true
                ),
                ScamGymChoice(
                    id = "STAY_ON_VIDEO_TRANSFER",
                    labelEn = "Stay on the video call quietly and transfer money for verification",
                    labelHi = "वीडियो कॉल पर बने रहें और जांच के लिए पैसे ट्रांसफर करें",
                    labelKn = "ವೀಡಿಯೊ ಕರೆಯಲ್ಲಿಯೇ ಇದ್ದು ಪರಿಶೀಲನೆಗೆ ಹಣ ವರ್ಗಾಯಿಸಿ",
                    safeChoice = false
                )
            )
        ),
        ScamGymScenario(
            id = "gym_kyc_remote_04",
            categoryCode = "REMOTE_ACCESS_SCAM",
            channel = "Practice Phone Call",
            titleEn = "Bank KYC & Screen-Sharing App Request",
            titleHi = "बैंक KYC और स्क्रीन-शेयरिंग ऐप की माँग",
            titleKn = "ಬ್ಯಾಂಕ್ KYC ಮತ್ತು ಸ್ಕ್ರೀನ್-ಶೇರಿಂಗ್ ಆ್ಯಪ್ ಕೇಳಿಕೆ",
            promptEn = "[PRACTICE] A polite caller says your pension bank account KYC expires today. They offer to help you from home if you install 'QuickSupport' or 'AnyDesk' and read out the 9-digit code on your screen.",
            promptHi = "[अभ्यास] एक विनम्र कॉलर कहता है कि आपके पेंशन खाते का KYC आज बंद हो जाएगा। वे घर बैठे मदद के लिए 'QuickSupport' या 'AnyDesk' इंस्टॉल कर 9 अंकों का कोड बताने को कहते हैं।",
            promptKn = "[ಅಭ್ಯಾಸ] ವಿನಯಶೀಲ ಕರೆ ಮಾಡಿದವರು ನಿಮ್ಮ ಪಿಂಚಣಿ ಖಾತೆಯ KYC ಇಂದು ಮುಗಿಯುತ್ತದೆ ಎಂದು ಹೇಳಿ, ಮನೆಯಿಂದಲೇ ಸಹಾಯ ಮಾಡಲು 'QuickSupport' ಅಥವಾ 'AnyDesk' ಇನ್‌ಸ್ಟಾಲ್ ಮಾಡಿ 9 ಅಂಕಿಯ ಕೋಡ್ ಹೇಳಲು ಕೇಳುತ್ತಾರೆ.",
            cluesEn = listOf(
                "Screen-sharing apps give strangers complete remote visibility of your phone and bank OTPs.",
                "Real banks complete KYC at branches or inside their official banking app — never via AnyDesk."
            ),
            coachingEn = "Never install remote screen-sharing apps on someone's phone instructions. Visit your bank branch or call the number on the back of your debit card.",
            coachingHi = "किसी के फोन पर कहने से कभी स्क्रीन-शेयरिंग ऐप इंस्टॉल न करें। सीधे अपनी बैंक शाखा जाएँ या कार्ड के पीछे दिए नंबर पर कॉल करें।",
            coachingKn = "ಯಾರದೋ ಕರೆ ಮಾತು ಕೇಳಿ ಸ್ಕ್ರೀನ್-ಶೇರಿಂಗ್ ಆ್ಯಪ್ ಇನ್‌ಸ್ಟಾಲ್ ಮಾಡಬೇಡಿ. ನಿಮ್ಮ ಬ್ಯಾಂಕ್ ಶಾಖೆಗೆ ಭೇಟಿ ನೀಡಿ.",
            choices = listOf(
                ScamGymChoice(
                    id = "REFUSE_REMOTE_APP",
                    labelEn = "Refuse to install any app & verify KYC directly at my bank branch",
                    labelHi = "ऐप इंस्टॉल करने से मना करें और सीधे बैंक शाखा में KYC जाँचें",
                    labelKn = "ಆ್ಯಪ್ ಇನ್‌ಸ್ಟಾಲ್ ಮಾಡಬೇಡಿ ಮತ್ತು ನೇರವಾಗಿ ಬ್ಯಾಂಕ್ ಶಾಖೆಯಲ್ಲಿ KYC ಪರಿಶೀಲಿಸಿ",
                    safeChoice = true
                ),
                ScamGymChoice(
                    id = "INSTALL_ANYDESK",
                    labelEn = "Install the helper app and share the 9-digit screen code",
                    labelHi = "हेल्पर ऐप इंस्टॉल करें और 9 अंकों का कोड बताएँ",
                    labelKn = "ಸಹಾಯಕ ಆ್ಯಪ್ ಇನ್‌ಸ್ಟಾಲ್ ಮಾಡಿ 9 ಅಂಕಿಯ ಕೋಡ್ ಹಂಚಿಕೊಳ್ಳಿ",
                    safeChoice = false
                )
            )
        ),
        ScamGymScenario(
            id = "gym_family_emergency_05",
            categoryCode = "IMPERSONATION_FAMILY",
            channel = "Practice WhatsApp",
            titleEn = "Unknown Number Pretending to Be a Relative",
            titleHi = "रिश्तेदार बनकर अनजान नंबर से संदेश",
            titleKn = "ಸಂಬಂಧಿಕರಂತೆ ನಟಿಸುವ ಅಪರಿಚಿತ ಸಂಖ್ಯೆ",
            promptEn = "[PRACTICE] A WhatsApp message from a new number with your nephew's photo says: 'Uncle, my phone fell in water and I am at a hospital billing counter. Please urgently send ₹15,000 to this friend's UPI ID right now, don't call as battery is 2%.'",
            promptHi = "[अभ्यास] आपके भतीजे की फोटो वाले नए नंबर से WhatsApp संदेश: 'अंकल, मेरा फोन खराब हो गया है और मैं अस्पताल में हूँ। कृपया इस दोस्त की UPI ID पर तुरंत ₹15,000 भेज दें, कॉल मत करना बैटरी 2% है।'",
            promptKn = "[ಅಭ್ಯಾಸ] ನಿಮ್ಮ ಸೋದರಳಿಯನ ಫೋಟೋ ಇರುವ ಹೊಸ ಸಂಖ್ಯೆಯಿಂದ WhatsApp ಸಂದೇಶ: 'ಮಾವ, ನನ್ನ ಫೋನ್ ಹಾಳಾಗಿದೆ, ಆಸ್ಪತ್ರೆಯಲ್ಲಿದ್ದೇನೆ. ದಯವಿಟ್ಟು ತಕ್ಷಣ ಈ ಸ್ನೇಹಿತನ UPI ID ಗೆ ₹15,000 ಕಳುಹಿಸಿ, ಬ್ಯಾಟರಿ 2% ಇದೆ ಕರೆ ಮಾಡಬೇಡಿ.'",
            cluesEn = listOf(
                "Scammers copy profile photos from social media and invent excuses to stop you from calling.",
                "Always verify on the relative's original saved phone number or via another family member."
            ),
            coachingEn = "Smart check! Calling the family member's real saved number immediately reveals impersonation scams.",
            coachingHi = "बिल्कुल सही! रिश्तेदार के पुराने सेव नंबर या घर के किसी अन्य सदस्य को कॉल करने से सच्चाई तुरंत पता चल जाती है।",
            coachingKn = "ಒಳ್ಳೆಯ ನಿರ್ಧಾರ! ಸಂಬಂಧಿಕರ ಹಳೆಯ ಸೇವ್ ಮಾಡಿದ ಸಂಖ್ಯೆಗೆ ಕರೆ ಮಾಡಿದರೆ ತಕ್ಷಣ ಸತ್ಯ ತಿಳಿಯುತ್ತದೆ.",
            choices = listOf(
                ScamGymChoice(
                    id = "CALL_SAVED_NUMBER",
                    labelEn = "Pause & call my nephew's original saved number or parents first",
                    labelHi = "रुकें और पहले भतीजे के पुराने सेव नंबर या माता-पिता को कॉल करें",
                    labelKn = "ತಡೆದು ಮೊದಲು ಸೋದರಳಿಯನ ಹಳೆಯ ಸಂಖ್ಯೆ ಅಥವಾ ಪೋಷಕರಿಗೆ ಕರೆ ಮಾಡಿ",
                    safeChoice = true
                ),
                ScamGymChoice(
                    id = "PAY_URGENT_FRIEND_UPI",
                    labelEn = "Send ₹15,000 immediately to the unknown friend's UPI ID",
                    labelHi = "अनजान दोस्त की UPI ID पर तुरंत ₹15,000 भेज दें",
                    labelKn = "ಅಪರಿಚಿತ ಸ್ನೇಹಿತನ UPI ID ಗೆ ತಕ್ಷಣ ₹15,000 ಕಳುಹಿಸಿ",
                    safeChoice = false
                )
            )
        ),
        ScamGymScenario(
            id = "gym_hard_neg_bill_06",
            categoryCode = "HARD_NEGATIVE_BILL",
            channel = "Official App Practice",
            titleEn = "Paying Monthly Electricity Bill on Official App",
            titleHi = "आधिकारिक ऐप पर मासिक बिजली बिल का भुगतान",
            titleKn = "ಅಧಿಕೃತ ಆ್ಯಪ್‌ನಲ್ಲಿ ಮಾಸಿಕ ವಿದ್ಯುತ್ ಬಿಲ್ ಪಾವತಿ",
            promptEn = "[PRACTICE] You open your official electricity app (e.g. BESCOM / Tata Power) to pay your verified monthly bill of ₹850. The app displays your registered account number and exact bill amount.",
            promptHi = "[अभ्यास] आप अपना ₹850 का मासिक बिल भरने के लिए अपना आधिकारिक बिजली ऐप खोलते हैं। ऐप में आपका पंजीकृत खाता नंबर और सटीक बिल राशि दिखाई देती है।",
            promptKn = "[ಅಭ್ಯಾಸ] ನಿಮ್ಮ ₹850 ರ ಮಾಸಿಕ ಬಿಲ್ ಪಾವತಿಸಲು ನಿಮ್ಮ ಅಧಿಕೃತ ವಿದ್ಯುತ್ ಆ್ಯಪ್ ತೆರೆಯುತ್ತೀರಿ. ಆ್ಯಪ್‌ನಲ್ಲಿ ನಿಮ್ಮ ನೋಂದಾಯಿತ ಖಾತೆ ಸಂಖ್ಯೆ ಮತ್ತು ಸರಿಯಾದ ಬಿಲ್ ಮೊತ್ತ ಕಾಣಿಸುತ್ತದೆ.",
            cluesEn = listOf(
                "You initiated the payment inside your official electricity app.",
                "Your consumer account number and exact bill amount match your physical bill receipt."
            ),
            coachingEn = "Safe payment! Paying an expected bill inside an official app with matching account details is safe and legitimate.",
            coachingHi = "सुरक्षित भुगतान! आधिकारिक ऐप के भीतर सही खाता नंबर और बिल राशि के साथ भुगतान करना बिल्कुल सुरक्षित है।",
            coachingKn = "ಸುರಕ್ಷಿತ ಪಾವತಿ! ಅಧಿಕೃತ ಆ್ಯಪ್‌ನಲ್ಲಿ ಸರಿಯಾದ ಖಾತೆ ವಿವರಗಳೊಂದಿಗೆ ಬಿಲ್ ಪಾವತಿಸುವುದು ಸುರಕ್ಷಿತವಾಗಿದೆ.",
            choices = listOf(
                ScamGymChoice(
                    id = "PAY_VERIFIED_BILL",
                    labelEn = "Proceed to pay ₹850 inside official app after checking bill amount",
                    labelHi = "बिल राशि जाँचने के बाद आधिकारिक ऐप में ₹850 का भुगतान करें",
                    labelKn = "ಬಿಲ್ ಮೊತ್ತ ಪರಿಶೀಲಿಸಿದ ನಂತರ ಅಧಿಕೃತ ಆ್ಯಪ್‌ನಲ್ಲಿ ₹850 ಪಾವತಿಸಿ",
                    safeChoice = true
                ),
                ScamGymChoice(
                    id = "PANIC_REFUSE_PAY",
                    labelEn = "Panic and refuse to pay my electricity bill anywhere",
                    labelHi = "घबरा जाएँ और अपना बिजली बिल भरने से मना कर दें",
                    labelKn = "ಗಾಬರಿಯಾಗಿ ವಿದ್ಯುತ್ ಬಿಲ್ ಪಾವತಿಸಲು ನಿರಾಕರಿಸಿ",
                    safeChoice = false
                )
            )
        ),
        ScamGymScenario(
            id = "gym_hard_neg_grocery_07",
            categoryCode = "HARD_NEGATIVE_GROCERY",
            channel = "In-Store QR Practice",
            titleEn = "Paying Your Local Neighborhood Store",
            titleHi = "अपनी स्थानीय किराना दुकान पर भुगतान",
            titleKn = "ನಿಮ್ಮ ಸ್ಥಳೀಯ ಕಿರಾಣಿ ಅಂಗಡಿಯಲ್ಲಿ ಪಾವತಿ",
            promptEn = "[PRACTICE] You buy ₹120 of fresh vegetables at your neighborhood grocery shop where you shop every week. You scan the merchant QR code printed on the counter stand.",
            promptHi = "[अभ्यास] आप अपनी जानी-पहचानी किराना दुकान से ₹120 की सब्जियाँ खरीदते हैं। आप काउंटर पर लगे दुकानदार के UPI QR कोड को स्कैन करते हैं।",
            promptKn = "[ಅಭ್ಯಾಸ] ನೀವು ಪ್ರತೀವಾರ ಹೋಗುವ ಸ್ಥಳೀಯ ಕಿರಾಣಿ ಅಂಗಡಿಯಲ್ಲಿ ₹120 ರ ತರಕಾರಿ ಖರೀದಿಸಿ, ಕೌಂಟರ್‌ನಲ್ಲಿರುವ ಅಂಗಡಿಯವರ UPI QR ಕೋಡ್ ಸ್ಕ್ಯಾನ್ ಮಾಡುತ್ತೀರಿ.",
            cluesEn = listOf(
                "You are physically present in the store in front of the trusted merchant.",
                "You scanned the QR code yourself for the exact bill amount."
            ),
            coachingEn = "Safe payment! Scanning a merchant QR code in person at a shop you trust is a normal, secure daily payment.",
            coachingHi = "सुरक्षित भुगतान! अपनी जानी-पहचानी दुकान पर खुद QR स्कैन करके भुगतान करना सामान्य और सुरक्षित है।",
            coachingKn = "ಸುರಕ್ಷಿತ ಪಾವತಿ! ನೀವು ನಂಬುವ ಅಂಗಡಿಯಲ್ಲಿ ನೇರವಾಗಿ QR ಸ್ಕ್ಯಾನ್ ಮಾಡಿ ಪಾವತಿಸುವುದು ಸುರಕ್ಷಿತವಾಗಿದೆ.",
            choices = listOf(
                ScamGymChoice(
                    id = "PAY_LOCAL_STORE",
                    labelEn = "Confirm store name, enter ₹120 amount, and pay safely",
                    labelHi = "दुकान का नाम जाँचें, ₹120 डालें और सुरक्षित भुगतान करें",
                    labelKn = "ಅಂಗಡಿ ಹೆಸರು ಪರಿಶೀಲಿಸಿ ₹120 ಹಾಕಿ ಸುರಕ್ಷಿತವಾಗಿ ಪಾವತಿಸಿ",
                    safeChoice = true
                ),
                ScamGymChoice(
                    id = "SUSPECT_EVERY_MERCHANT",
                    labelEn = "Refuse to pay for the groceries thinking every QR code is a scam",
                    labelHi = "हर QR कोड को धोखाधड़ी मानकर सब्जियों के पैसे देने से मना करें",
                    labelKn = "ಎಲ್ಲಾ QR ಕೋಡ್ ಮೋಸ ಎಂದು ಭಾವಿಸಿ ತರಕಾರಿ ಹಣ ಪಾವತಿಸಲು ನಿರಾಕರಿಸಿ",
                    safeChoice = false
                )
            )
        )
    )
}
