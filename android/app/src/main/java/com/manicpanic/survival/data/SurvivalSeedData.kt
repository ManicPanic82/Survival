package com.manicpanic.survival.data

import com.manicpanic.survival.data.knowledge.KnowledgeEntity
import com.manicpanic.survival.data.knowledge.SourceEntity
import com.manicpanic.survival.data.preparedness.PreparednessItemEntity

object SurvivalSeedData {
    val sources: List<SourceEntity> = listOf(
        SourceEntity(
            sourceId = "uk-nhs-999",
            title = "When to call 999",
            authority = "NHS (England / UK)",
            url = "https://www.nhs.uk/nhs-services/urgent-and-emergency-care-services/when-to-call-999/",
            jurisdiction = "UK",
            licenceNote = "Reference URL recorded; full text requires editorial/licence verification before APPROVED status.",
            retrievedAtIso = "2026-11-28"
        ),
        SourceEntity(
            sourceId = "uk-brc-bleeding",
            title = "First aid for someone who is bleeding heavily",
            authority = "British Red Cross",
            url = "https://www.redcross.org.uk/first-aid/learn-first-aid/bleeding-heavily",
            jurisdiction = "UK",
            licenceNote = "Reference URL recorded; requires clinical & licence review before APPROVED status.",
            retrievedAtIso = "2026-11-28"
        ),
        SourceEntity(
            sourceId = "uk-nhs-burns",
            title = "Burns and scalds",
            authority = "NHS",
            url = "https://www.nhs.uk/conditions/burns-and-scalds/",
            jurisdiction = "UK",
            licenceNote = "Reference URL recorded; requires clinical & licence review before APPROVED status.",
            retrievedAtIso = "2026-11-28"
        ),
        SourceEntity(
            sourceId = "uk-nhs-hypothermia",
            title = "Hypothermia",
            authority = "NHS",
            url = "https://www.nhs.uk/conditions/hypothermia/",
            jurisdiction = "UK",
            licenceNote = "Reference URL recorded; requires clinical & licence review before APPROVED status.",
            retrievedAtIso = "2026-11-28"
        ),
        SourceEntity(
            sourceId = "uk-nhs-heat",
            title = "Heat exhaustion and heatstroke",
            authority = "NHS",
            url = "https://www.nhs.uk/conditions/heat-exhaustion-heatstroke/",
            jurisdiction = "UK",
            licenceNote = "Reference URL recorded; requires clinical & licence review before APPROVED status.",
            retrievedAtIso = "2026-11-28"
        ),
        SourceEntity(
            sourceId = "uk-gov-prepare",
            title = "Prepare for emergencies",
            authority = "UK Government (GOV.UK)",
            url = "https://prepare.campaign.gov.uk/",
            jurisdiction = "UK",
            licenceNote = "Open Government Licence candidate; requires editorial review before APPROVED status.",
            retrievedAtIso = "2026-11-28"
        ),
        SourceEntity(
            sourceId = "uk-mrew-signal",
            title = "Mountain safety & distress signalling",
            authority = "Mountain Rescue England and Wales",
            url = "https://www.mountain.rescue.org.uk/",
            jurisdiction = "UK",
            licenceNote = "Reference URL recorded; requires editorial review before APPROVED status.",
            retrievedAtIso = "2026-11-28"
        )
    )

    val knowledgeRecords: List<KnowledgeEntity> = listOf(
        KnowledgeEntity(
            id = "uk-emergency-calls",
            category = "Emergency",
            topic = "Emergency Services",
            scenario = "Life-threatening emergency in the UK",
            title = "UK Emergency Contacts (999 / 112 & 111)",
            summary = "Call 999 or 112 for immediate life-threatening emergencies. Use NHS 111 for urgent non-emergency medical advice.",
            content = "In the UK, call 999 or 112 for police, ambulance, fire and rescue, or coastguard when life, safety, or property is at immediate risk. If you cannot speak on a mobile 999 call, stay on the line and dial 55 when prompted (Silent Solution) so police know it is an emergency. For urgent medical help that is not life-threatening, contact NHS 111.",
            warnings = "Emergency numbers above apply to the United Kingdom only. Do not assume 999 or 111 applies abroad.",
            escalation = "If someone is unconscious, not breathing normally, having chest pain, or bleeding severely, call 999 or 112 immediately.",
            priority = "CRITICAL",
            jurisdiction = "UK",
            language = "en",
            sourceId = "uk-nhs-999",
            sourceTitle = "NHS: When to call 999",
            sourceUrl = "https://www.nhs.uk/nhs-services/urgent-and-emergency-care-services/when-to-call-999/",
            reviewedAtEpochDay = null,
            reviewStatus = "PENDING_REVIEW",
            version = 1
        ),
        KnowledgeEntity(
            id = "uk-firstaid-bleeding",
            category = "First Aid",
            topic = "Trauma & Bleeding",
            scenario = "Severe external bleeding",
            title = "Severe Bleeding Control",
            summary = "Apply firm, continuous direct pressure with a clean dressing and call 999 immediately.",
            content = "Ensure scene safety first. Expose the wound and apply firm, continuous direct pressure using a sterile dressing or clean cloth. If blood soaks through, do not remove the first dressing—place another dressing on top and maintain pressure. Keep the casualty lying down and warm.",
            warnings = "Do not remove embedded objects from a wound; apply pressure around the object instead.",
            escalation = "Call 999/112 immediately for severe, spurting, or uncontrolled bleeding, or signs of shock.",
            priority = "CRITICAL",
            jurisdiction = "UK",
            language = "en",
            sourceId = "uk-brc-bleeding",
            sourceTitle = "British Red Cross: Bleeding heavily",
            sourceUrl = "https://www.redcross.org.uk/first-aid/learn-first-aid/bleeding-heavily",
            reviewedAtEpochDay = null,
            reviewStatus = "PENDING_REVIEW",
            version = 1
        ),
        KnowledgeEntity(
            id = "uk-firstaid-burns",
            category = "First Aid",
            topic = "Burns & Scalds",
            scenario = "Thermal burn or scald",
            title = "Thermal Burn Care",
            summary = "Cool under cool running water for 20 minutes, remove jewellery if not stuck, and cover loosely.",
            content = "Move the person away from the heat source. Cool the burn under cool (not ice-cold) running water for at least 20 minutes. Gently remove watches, rings, or loose clothing near the burn unless stuck to the skin. Cover loosely lengthways with clean cling film or a sterile non-fluffy dressing.",
            warnings = "Never apply ice, butter, oil, creams, or adhesive dressings, and do not burst blisters.",
            escalation = "Call 999/112 for large, deep, facial, airway, chemical, or electrical burns, or burns in infants.",
            priority = "URGENT",
            jurisdiction = "UK",
            language = "en",
            sourceId = "uk-nhs-burns",
            sourceTitle = "NHS: Burns and scalds",
            sourceUrl = "https://www.nhs.uk/conditions/burns-and-scalds/",
            reviewedAtEpochDay = null,
            reviewStatus = "PENDING_REVIEW",
            version = 1
        ),
        KnowledgeEntity(
            id = "uk-firstaid-hypothermia",
            category = "First Aid",
            topic = "Cold Exposure",
            scenario = "Suspected hypothermia",
            title = "Hypothermia Recognition & Warming",
            summary = "Move out of wind and wet clothes, insulate from the ground, and warm the core gradually.",
            content = "Look for shivering, pale cold skin, slurred speech, slow breathing, or confusion. Move the person to dry shelter, replace wet clothing with dry layers, cover the head, and insulate from cold ground. Warm the core gradually with blankets and body heat. Offer warm sweet drinks only if fully alert.",
            warnings = "Do not use direct hot water, hot baths, heating pads, or alcohol, and do not rub limbs.",
            escalation = "Call 999/112 if shivering stops, breathing slows, or the casualty becomes drowsy or unresponsive.",
            priority = "URGENT",
            jurisdiction = "UK",
            language = "en",
            sourceId = "uk-nhs-hypothermia",
            sourceTitle = "NHS: Hypothermia",
            sourceUrl = "https://www.nhs.uk/conditions/hypothermia/",
            reviewedAtEpochDay = null,
            reviewStatus = "PENDING_REVIEW",
            version = 1
        ),
        KnowledgeEntity(
            id = "uk-firstaid-heatstroke",
            category = "First Aid",
            topic = "Heat Illness",
            scenario = "Heat exhaustion vs. heatstroke",
            title = "Heat Exhaustion & Heatstroke",
            summary = "Move to shade, cool with wet cloths and sips of water; call 999 if confusion or collapse occurs.",
            content = "For heat exhaustion (headache, dizziness, heavy sweating, cramps), move to a cool shaded place, lie down with legs slightly raised, give cool water, and cool skin with wet cloths or fan. If confusion, seizure, loss of consciousness, or skin hot/unresponsive to cooling develops, treat as heatstroke.",
            warnings = "Do not force fluids into anyone who is confused, vomiting, or drowsy.",
            escalation = "Heatstroke is a medical emergency—call 999/112 immediately if mental state changes or symptoms worsen after 30 minutes.",
            priority = "URGENT",
            jurisdiction = "UK",
            language = "en",
            sourceId = "uk-nhs-heat",
            sourceTitle = "NHS: Heat exhaustion and heatstroke",
            sourceUrl = "https://www.nhs.uk/conditions/heat-exhaustion-heatstroke/",
            reviewedAtEpochDay = null,
            reviewStatus = "PENDING_REVIEW",
            version = 1
        ),
        KnowledgeEntity(
            id = "uk-water-boiling",
            category = "Water",
            topic = "Water Treatment",
            scenario = "Treating suspect drinking water",
            title = "Purify Water by Boiling",
            summary = "Filter cloudy water through a clean cloth, then bring to a rolling boil for 1 minute.",
            content = "If mains water is disrupted and you must use stored or collected water, strain cloudy water through a clean cloth or coffee filter first. Bring water to a full rolling boil for at least 1 minute (3 minutes at high altitude). Let it cool naturally in a clean, covered container.",
            warnings = "Boiling kills biological pathogens but does not remove chemical, fuel, or heavy-metal contamination.",
            escalation = "Follow local UK water utility boil-water notices and contact NHS 111 if persistent vomiting or diarrhoea occurs.",
            priority = "NORMAL",
            jurisdiction = "UK",
            language = "en",
            sourceId = "uk-gov-prepare",
            sourceTitle = "GOV.UK: Prepare for emergencies",
            sourceUrl = "https://prepare.campaign.gov.uk/",
            reviewedAtEpochDay = null,
            reviewStatus = "PENDING_REVIEW",
            version = 1
        ),
        KnowledgeEntity(
            id = "uk-water-bleach",
            category = "Water",
            topic = "Chemical Disinfection",
            scenario = "Disinfecting water when boiling is impossible",
            title = "Emergency Chemical Disinfection",
            summary = "Use unscented household bleach or water purification tablets according to concentration.",
            content = "Only if boiling is not possible, use unscented liquid household bleach (5%–9% sodium hypochlorite) with no fragrances or thickeners. Add 2 drops per litre of clear water (4 drops if cloudy), stir thoroughly, and stand for 30 minutes. A faint chlorine smell should remain.",
            warnings = "Never use scented, colour-safe, or thickened bleach. Do not use if chemical contamination is suspected.",
            escalation = "Seek medical advice via NHS 111 or 999 immediately if concentrated bleach is swallowed.",
            priority = "NORMAL",
            jurisdiction = "UK",
            language = "en",
            sourceId = "uk-gov-prepare",
            sourceTitle = "GOV.UK: Prepare for emergencies",
            sourceUrl = "https://prepare.campaign.gov.uk/",
            reviewedAtEpochDay = null,
            reviewStatus = "PENDING_REVIEW",
            version = 1
        ),
        KnowledgeEntity(
            id = "uk-shelter-insulation",
            category = "Shelter",
            topic = "Cold Weather & Power Loss",
            scenario = "Staying warm during a UK winter outage or outdoors",
            title = "Ground Insulation & Heat Retention",
            summary = "Insulate beneath your body, close off one small room indoors, and block draughts.",
            content = "Indoors during a power outage, gather in a single small room, close curtains and doors, and layer clothing rather than relying on one heavy coat. Outdoors, cold ground conducts heat rapidly—layer cardboard, foam mats, dry leaves, or pine boughs beneath you and block wind.",
            warnings = "Never bring barbecues, camp stoves, or fuel-burning heaters indoors or into enclosed tents due to lethal carbon monoxide.",
            escalation = "Call 999/112 if anyone shows signs of carbon monoxide poisoning (headache, dizziness, nausea, confusion) or severe hypothermia.",
            priority = "URGENT",
            jurisdiction = "UK",
            language = "en",
            sourceId = "uk-gov-prepare",
            sourceTitle = "GOV.UK: Prepare for emergencies",
            sourceUrl = "https://prepare.campaign.gov.uk/",
            reviewedAtEpochDay = null,
            reviewStatus = "PENDING_REVIEW",
            version = 1
        ),
        KnowledgeEntity(
            id = "uk-fire-safety",
            category = "Fire",
            topic = "Safe Outdoor Fire",
            scenario = "Emergency outdoor fire",
            title = "Three-Stage Fire Lay & Extinguishment",
            summary = "Clear to mineral soil, stage dry tinder/kindling/fuel, and extinguish completely with water.",
            content = "Clear flammable leaf litter and roots down to mineral soil in a 1 m radius. Stage dry tinder, pencil-thin kindling, and wrist-thick fuel wood before lighting. Keep water or soil beside the fire at all times, and drown, stir, and feel for heat before leaving.",
            warnings = "Observe local UK wildfire/moorland fire bans and never light fires on peat soil, which can smoulder underground.",
            escalation = "If a fire spreads beyond control, evacuate immediately and call 999 for Fire and Rescue.",
            priority = "NORMAL",
            jurisdiction = "UK",
            language = "en",
            sourceId = "uk-gov-prepare",
            sourceTitle = "GOV.UK: Prepare for emergencies",
            sourceUrl = "https://prepare.campaign.gov.uk/",
            reviewedAtEpochDay = null,
            reviewStatus = "PENDING_REVIEW",
            version = 1
        ),
        KnowledgeEntity(
            id = "uk-signaling-distress",
            category = "Signaling",
            topic = "Mountain & Coastal Distress",
            scenario = "Signalling rescuers when communications fail",
            title = "UK Distress Signal (6 Blasts / Flashes)",
            summary = "Give 6 whistle blasts or torch flashes in 1 minute, pause 1 minute, and repeat.",
            content = "In the UK (Mountain Rescue convention), the standard distress signal is 6 whistle blasts or 6 torch flashes evenly spaced over 1 minute, followed by a 1-minute pause, repeating until help arrives. A whistle carries much farther than shouting and conserves energy.",
            warnings = "Do not shine bright lights directly at aircraft cockpits or moving vehicles.",
            escalation = "If you obtain intermittent mobile signal, text 999 if registered with emergencySMS, or dial 999/112.",
            priority = "NORMAL",
            jurisdiction = "UK",
            language = "en",
            sourceId = "uk-mrew-signal",
            sourceTitle = "Mountain Rescue England & Wales",
            sourceUrl = "https://www.mountain.rescue.org.uk/",
            reviewedAtEpochDay = null,
            reviewStatus = "PENDING_REVIEW",
            version = 1
        )
    )

    val preparednessItems: List<PreparednessItemEntity> = listOf(
        PreparednessItemEntity(
            id = "prep-water",
            category = "Water & Food",
            title = "3-Day Bottled Water (10 L/person)",
            detail = "Store sealed drinking water for drinking, basic hygiene, and infant formula if needed.",
            isChecked = false
        ),
        PreparednessItemEntity(
            id = "prep-food",
            category = "Water & Food",
            title = "72-Hour Non-Perishable Food",
            detail = "Tinned meals, dry staples, energy bars, and a manual tin opener.",
            isChecked = false
        ),
        PreparednessItemEntity(
            id = "prep-firstaid",
            category = "Medical & Tools",
            title = "First-Aid Kit & Essential Meds",
            detail = "Sterile dressings, bandages, gloves, thermometer, and spare prescription medication.",
            isChecked = false
        ),
        PreparednessItemEntity(
            id = "prep-light",
            category = "Medical & Tools",
            title = "Torch, Batteries & Power Bank",
            detail = "Wind-up or battery torch, battery-powered radio, and a charged power bank.",
            isChecked = false
        ),
        PreparednessItemEntity(
            id = "prep-signal",
            category = "Medical & Tools",
            title = "Whistle, Foil Blanket & Warm Layers",
            detail = "Compact signalling and warmth essentials for power cuts or grab-bags.",
            isChecked = false
        ),
        PreparednessItemEntity(
            id = "prep-plan",
            category = "Documents & Plan",
            title = "Written Contacts & Household Plan",
            detail = "Paper copy of family numbers, NHS/GP details, utility shut-off locations, and meeting point.",
            isChecked = false
        )
    )
}
