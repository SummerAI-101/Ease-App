package com.healthdiary.app.ui.icons

import androidx.annotation.DrawableRes
import com.healthdiary.app.R

data class EaseGlyph(@DrawableRes val drawable: Int, val mirrorInRtl: Boolean = false)

/** Square raster masks cropped from the ImageGen icon atlases. */
object EaseIcons {
    // Navigation and primary actions
    val Home = EaseGlyph(R.drawable.glyph_home)
    val TabHomeSolid = EaseGlyph(R.drawable.glyph_tab_home_solid)
    val TabDietSolid = EaseGlyph(R.drawable.glyph_tab_diet_solid)
    val TabExerciseSolid = EaseGlyph(R.drawable.glyph_tab_exercise_solid)
    val TabProfileSolid = EaseGlyph(R.drawable.glyph_tab_profile_solid)
    val QuickCameraBold = EaseGlyph(R.drawable.glyph_quick_camera_bold)
    val QuickPlusBold = EaseGlyph(R.drawable.glyph_quick_plus_bold)
    val Restaurant = EaseGlyph(R.drawable.glyph_restaurant)
    val CookingOil = EaseGlyph(R.drawable.glyph_cooking_oil)
    val DirectionsRun = EaseGlyph(R.drawable.glyph_directions_run)
    val Person = EaseGlyph(R.drawable.glyph_person)
    val Today = EaseGlyph(R.drawable.glyph_today)
    val CheckIn = EaseGlyph(R.drawable.glyph_check_in)
    val CheckInDone = EaseGlyph(R.drawable.glyph_check_in_done)
    val StartWorkout = EaseGlyph(R.drawable.glyph_start_workout)
    val StepCount = EaseGlyph(R.drawable.glyph_step_count)
    val FitnessCenter = EaseGlyph(R.drawable.glyph_fitness_center)
    val Settings = EaseGlyph(R.drawable.glyph_settings)
    val MailOutline = EaseGlyph(R.drawable.glyph_mail_outline)
    val Add = EaseGlyph(R.drawable.glyph_add)
    val Close = EaseGlyph(R.drawable.glyph_close)
    val Check = EaseGlyph(R.drawable.glyph_check)
    val MoreHoriz = EaseGlyph(R.drawable.glyph_more_horiz)
    val KeyboardArrowLeft = EaseGlyph(R.drawable.glyph_keyboard_arrow_left, mirrorInRtl = true)
    val KeyboardArrowRight = EaseGlyph(R.drawable.glyph_keyboard_arrow_right, mirrorInRtl = true)
    val ExpandMore = EaseGlyph(R.drawable.glyph_expand_more)
    val Fold = EaseGlyph(R.drawable.glyph_fold)
    val SendUp = EaseGlyph(R.drawable.glyph_send_up, mirrorInRtl = true)
    val Share = EaseGlyph(R.drawable.glyph_share, mirrorInRtl = true)
    val PhotoCamera = EaseGlyph(R.drawable.glyph_photo_camera)
    val Search = EaseGlyph(R.drawable.glyph_search)
    val Points = EaseGlyph(R.drawable.glyph_points)

    // Editing and controls
    val ArrowRight = EaseGlyph(R.drawable.glyph_arrow_right, mirrorInRtl = true)
    val Height = EaseGlyph(R.drawable.glyph_height)
    val Remove = EaseGlyph(R.drawable.glyph_remove)
    val Pause = EaseGlyph(R.drawable.glyph_pause)
    val Edit = EaseGlyph(R.drawable.glyph_edit)
    val EditNote = EaseGlyph(R.drawable.glyph_edit_note)
    val DeleteOutline = EaseGlyph(R.drawable.glyph_delete_outline)
    val ContentCopy = EaseGlyph(R.drawable.glyph_content_copy)
    val Download = EaseGlyph(R.drawable.glyph_download)
    val DragHandle = EaseGlyph(R.drawable.glyph_drag_handle)
    val Tune = EaseGlyph(R.drawable.glyph_tune)
    val Loop = EaseGlyph(R.drawable.glyph_loop)
    val Refresh = EaseGlyph(R.drawable.glyph_refresh)
    val FullscreenDiagonal = EaseGlyph(R.drawable.glyph_fullscreen_diagonal)
    val OpenInNew = EaseGlyph(R.drawable.glyph_open_in_new, mirrorInRtl = true)
    val Backspace = EaseGlyph(R.drawable.glyph_backspace, mirrorInRtl = true)
    val Undo = EaseGlyph(R.drawable.glyph_undo, mirrorInRtl = true)
    val Redo = EaseGlyph(R.drawable.glyph_redo, mirrorInRtl = true)
    val SwapVert = EaseGlyph(R.drawable.glyph_swap_vert)
    val VerticalAlignTop = EaseGlyph(R.drawable.glyph_vertical_align_top)
    val Visibility = EaseGlyph(R.drawable.glyph_visibility)
    val VisibilityOff = EaseGlyph(R.drawable.glyph_visibility_off)
    val AddCircle = EaseGlyph(R.drawable.glyph_add_circle)
    val RemoveCircleOutline = EaseGlyph(R.drawable.glyph_remove_circle_outline)
    val CheckCircle = EaseGlyph(R.drawable.glyph_check_circle)

    // Utilities
    val PlayArrow = EaseGlyph(R.drawable.glyph_play_arrow)
    val PlayCircleOutline = EaseGlyph(R.drawable.glyph_play_circle_outline)
    val PauseCircleOutline = EaseGlyph(R.drawable.glyph_pause_circle_outline)
    val Info = EaseGlyph(R.drawable.glyph_info)
    val ErrorOutline = EaseGlyph(R.drawable.glyph_error_outline)
    val PriorityHigh = EaseGlyph(R.drawable.glyph_priority_high)
    val WarningAmber = EaseGlyph(R.drawable.glyph_warning_amber)
    val Block = EaseGlyph(R.drawable.glyph_block)
    val CalendarMonth = EaseGlyph(R.drawable.glyph_calendar_month)
    val EventNote = EaseGlyph(R.drawable.glyph_event_note, mirrorInRtl = true)
    val Schedule = EaseGlyph(R.drawable.glyph_schedule)
    val Alarm = EaseGlyph(R.drawable.glyph_alarm)
    val NotificationsNone = EaseGlyph(R.drawable.glyph_notifications_none)
    val NotificationsActive = EaseGlyph(R.drawable.glyph_notifications_active)
    val LocalFireDepartment = EaseGlyph(R.drawable.glyph_local_fire_department)
    val ActivityCapture = EaseGlyph(R.drawable.glyph_activity_capture)
    val Lock = EaseGlyph(R.drawable.glyph_lock)
    val Mic = EaseGlyph(R.drawable.glyph_mic)
    val CloudQueue = EaseGlyph(R.drawable.glyph_cloud_queue)
    val CloudSync = EaseGlyph(R.drawable.glyph_cloud_sync)
    val CloudOff = EaseGlyph(R.drawable.glyph_cloud_off)
    val Bolt = EaseGlyph(R.drawable.glyph_bolt)
    val FlashOff = EaseGlyph(R.drawable.glyph_flash_off)
    val FlashAuto = EaseGlyph(R.drawable.glyph_flash_auto)
    val BatterySaver = EaseGlyph(R.drawable.glyph_battery_saver)

    // Health and meals
    val RiceBowl = EaseGlyph(R.drawable.glyph_rice_bowl)
    val Carb = EaseGlyph(R.drawable.glyph_carb)
    val Protein = EaseGlyph(R.drawable.glyph_protein)
    val WaterDrop = EaseGlyph(R.drawable.glyph_water_drop)
    val MonitorWeight = EaseGlyph(R.drawable.glyph_monitor_weight)
    val FreeBreakfast = EaseGlyph(R.drawable.glyph_free_breakfast)
    val LocalCafe = EaseGlyph(R.drawable.glyph_local_cafe)
    val Cup = EaseGlyph(R.drawable.glyph_cup)
    val Eco = EaseGlyph(R.drawable.glyph_eco)
    val EmojiNature = EaseGlyph(R.drawable.glyph_emoji_nature)
    val Cookie = EaseGlyph(R.drawable.glyph_cookie)
    val Fastfood = EaseGlyph(R.drawable.glyph_fastfood)
    val TakeoutDining = EaseGlyph(R.drawable.glyph_takeout_dining)
    val SetMeal = EaseGlyph(R.drawable.glyph_set_meal)
    val Blender = EaseGlyph(R.drawable.glyph_blender)
    val Nightlight = EaseGlyph(R.drawable.glyph_nightlight)
    val HealthAndSafety = EaseGlyph(R.drawable.glyph_health_and_safety)
    val VerifiedUser = EaseGlyph(R.drawable.glyph_verified_user)
    val MedicalServices = EaseGlyph(R.drawable.glyph_medical_services)
    val Medication = EaseGlyph(R.drawable.glyph_medication)
    val Flag = EaseGlyph(R.drawable.glyph_flag)
    val EmojiEvents = EaseGlyph(R.drawable.glyph_emoji_events)
    val BarChart = EaseGlyph(R.drawable.glyph_bar_chart)
    val Insights = EaseGlyph(R.drawable.glyph_insights)
    val Straighten = EaseGlyph(R.drawable.glyph_straighten)

    // Tools and communication
    val Organize = EaseGlyph(R.drawable.glyph_organize)
    val AllTools = EaseGlyph(R.drawable.glyph_all_tools)
    val AllNotes = EaseGlyph(R.drawable.glyph_all_notes)
    val MenuBook = EaseGlyph(R.drawable.glyph_menu_book, mirrorInRtl = true)
    val FileOpen = EaseGlyph(R.drawable.glyph_file_open)
    val SkinChat = EaseGlyph(R.drawable.glyph_skin_chat)
    val CareMessage = EaseGlyph(R.drawable.glyph_care_message)
    val Forum = EaseGlyph(R.drawable.glyph_forum)
    val Group = EaseGlyph(R.drawable.glyph_group)
    val PersonAdd = EaseGlyph(R.drawable.glyph_person_add)
    val FavoriteBorder = EaseGlyph(R.drawable.glyph_favorite_border)
    val Favorite = EaseGlyph(R.drawable.glyph_favorite)
    val StarBorder = EaseGlyph(R.drawable.glyph_star_border)
    val MemberGem = EaseGlyph(R.drawable.glyph_member_gem)
    val AutoAwesome = EaseGlyph(R.drawable.glyph_auto_awesome)
    val AutoFixHigh = EaseGlyph(R.drawable.glyph_auto_fix_high)
    val TipsAndUpdates = EaseGlyph(R.drawable.glyph_tips_and_updates)
    val TextFields = EaseGlyph(R.drawable.glyph_text_fields)
    val Palette = EaseGlyph(R.drawable.glyph_palette)
    val PhotoLibrary = EaseGlyph(R.drawable.glyph_photo_library)
    val Cameraswitch = EaseGlyph(R.drawable.glyph_cameraswitch)
    val SmartToy = EaseGlyph(R.drawable.glyph_smart_toy)
    val School = EaseGlyph(R.drawable.glyph_school)
    val Face = EaseGlyph(R.drawable.glyph_face)
    val Pets = EaseGlyph(R.drawable.glyph_pets)

    // Spending and daily life
    val ReceiptLong = EaseGlyph(R.drawable.glyph_receipt_long)
    val Payments = EaseGlyph(R.drawable.glyph_payments)
    val Wallet = EaseGlyph(R.drawable.glyph_wallet)
    val Savings = EaseGlyph(R.drawable.glyph_savings)
    val AccountBalance = EaseGlyph(R.drawable.glyph_account_balance)
    val ShoppingBag = EaseGlyph(R.drawable.glyph_shopping_bag)
    val LocalGroceryStore = EaseGlyph(R.drawable.glyph_local_grocery_store)
    val Work = EaseGlyph(R.drawable.glyph_work)
    val CardGiftcard = EaseGlyph(R.drawable.glyph_card_giftcard)
    val Checkroom = EaseGlyph(R.drawable.glyph_checkroom)
    val PhoneAndroid = EaseGlyph(R.drawable.glyph_phone_android)
    val Computer = EaseGlyph(R.drawable.glyph_computer)
    val Wifi = EaseGlyph(R.drawable.glyph_wifi)
    val LocalLaundryService = EaseGlyph(R.drawable.glyph_local_laundry_service)
    val Hotel = EaseGlyph(R.drawable.glyph_hotel)
    val Yard = EaseGlyph(R.drawable.glyph_yard)
    val VolunteerActivism = EaseGlyph(R.drawable.glyph_volunteer_activism)
    val Build = EaseGlyph(R.drawable.glyph_build)
    val SportsEsports = EaseGlyph(R.drawable.glyph_sports_esports)
    val Movie = EaseGlyph(R.drawable.glyph_movie)
    val Subscriptions = EaseGlyph(R.drawable.glyph_subscriptions)
    val MusicNote = EaseGlyph(R.drawable.glyph_music_note)
    val DirectionsBus = EaseGlyph(R.drawable.glyph_directions_bus)
    val DirectionsCar = EaseGlyph(R.drawable.glyph_directions_car)

    // Categories and moods
    val LocalTaxi = EaseGlyph(R.drawable.glyph_local_taxi)
    val LocalShipping = EaseGlyph(R.drawable.glyph_local_shipping)
    val Train = EaseGlyph(R.drawable.glyph_train)
    val Flight = EaseGlyph(R.drawable.glyph_flight)
    val DirectionsBike = EaseGlyph(R.drawable.glyph_directions_bike, mirrorInRtl = true)
    val Target = EaseGlyph(R.drawable.glyph_target)
    val Inbox = EaseGlyph(R.drawable.glyph_inbox)
    val LifeCalendar = EaseGlyph(R.drawable.glyph_life_calendar)
    val FoodCalendar = EaseGlyph(R.drawable.glyph_food_calendar)
    val ImportantDays = EaseGlyph(R.drawable.glyph_important_days)
    val FoodLibrary = EaseGlyph(R.drawable.glyph_food_library)
    val Collage = EaseGlyph(R.drawable.glyph_collage)
    val GutDiary = EaseGlyph(R.drawable.glyph_gut_diary)
    val TrendingUp = EaseGlyph(R.drawable.glyph_trending_up, mirrorInRtl = true)
    val TrendingDown = EaseGlyph(R.drawable.glyph_trending_down, mirrorInRtl = true)
    val Mood = EaseGlyph(R.drawable.glyph_mood)
    val SentimentVerySatisfied = EaseGlyph(R.drawable.glyph_sentiment_very_satisfied)
    val SentimentNeutral = EaseGlyph(R.drawable.glyph_sentiment_neutral)
    val SentimentDissatisfied = EaseGlyph(R.drawable.glyph_sentiment_dissatisfied)
    val SentimentVeryDissatisfied = EaseGlyph(R.drawable.glyph_sentiment_very_dissatisfied)
    val ChildCare = EaseGlyph(R.drawable.glyph_child_care)
    val NoteBook = EaseGlyph(R.drawable.glyph_note_book)

    // Drinks and reference shapes
    val SodaBottle = EaseGlyph(R.drawable.glyph_soda_bottle)
    val TeaCup = EaseGlyph(R.drawable.glyph_tea_cup)
    val JuiceGlass = EaseGlyph(R.drawable.glyph_juice_glass)
    val SparklingGlass = EaseGlyph(R.drawable.glyph_sparkling_glass)
    val MilkCarton = EaseGlyph(R.drawable.glyph_milk_carton)
    val BlankMood = EaseGlyph(R.drawable.glyph_blank_mood)
    val StoolType1 = EaseGlyph(R.drawable.glyph_stool_type1)
    val StoolType2 = EaseGlyph(R.drawable.glyph_stool_type2)
    val StoolType3 = EaseGlyph(R.drawable.glyph_stool_type3)
    val StoolType4 = EaseGlyph(R.drawable.glyph_stool_type4)
    val StoolType5 = EaseGlyph(R.drawable.glyph_stool_type5)
    val StoolType6 = EaseGlyph(R.drawable.glyph_stool_type6)
    val StoolType7 = EaseGlyph(R.drawable.glyph_stool_type7)

    // Alternative names for the same action or glyph.
    val Send = SendUp
    val KeyboardArrowDown = ExpandMore
    val ChevronRight = KeyboardArrowRight
    val ChevronLeft = KeyboardArrowLeft
    val ArrowBack = KeyboardArrowLeft
    val ArrowForward = ArrowRight
    val Delete = DeleteOutline
    val SaveAlt = Download
    val SystemUpdateAlt = Download
    val RestartAlt = Refresh
    val OpenInFull = FullscreenDiagonal
    val AddCircleOutline = AddCircle
    val Warning = WarningAmber
    val DateRange = CalendarMonth
    val CalendarToday = Today
    val DinnerDining = Restaurant
    val LunchDining = RiceBowl
    val Egg = Protein
    val Grain = Carb
    val LocalDrink = Cup
    val Spa = Eco
    val DirectionsRunEmphasized = DirectionsRun
    val Bedtime = Nightlight
    val Security = VerifiedUser
    val LocalPharmacy = Medication
    val QueryStats = Insights
    val TrendingFlat = ArrowRight
    val NoteStack = AllNotes
    val People = Group
    val Image = PhotoLibrary
    val FlashOn = Bolt
    val SentimentSatisfied = Mood
    val AccountBalanceWallet = Wallet
    val Inventory2 = EaseGlyph(R.drawable.glyph_inventory2)
    val WorkOutline = Work
    val GridView = AllTools
    val ExpandLess = Fold
    val Footsteps = StepCount
    val KeyboardArrowUp = ExpandLess
    val DirectionsWalk = EaseGlyph(R.drawable.glyph_directions_walk)
}
