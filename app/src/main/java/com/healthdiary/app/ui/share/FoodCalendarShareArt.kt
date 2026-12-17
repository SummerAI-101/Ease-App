package com.healthdiary.app.ui.share

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.ui.components.ShareText as Text
import com.healthdiary.app.ui.components.FoodSticker
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.MealType

/** A complete designed keepsake, rendered directly into the shared export layer. */
@Composable
internal fun FoodCalendarShareArt(source: ShareCardSource.FoodCalendar,style: Int,modifier: Modifier=Modifier,albumPage: Int=0) {
    val colors=MaterialTheme.colorScheme
    val accent=colors.primary
    val ink=colors.onSurface
    val faint=colors.onSurfaceVariant
    val groups=remember(source.records) { source.records.groupBy { it.date }.toSortedMap() }
    val meals=groups.values.sumOf { records -> records.map { it.mealType }.distinct().size }
    val average=if(groups.isEmpty()) 0f else source.records.sumOf { it.kcal.toDouble() }.toFloat()/groups.size
    val albumPages=remember(source.records) { foodAlbumPages(source.records) }
    val currentAlbumPage=albumPage.coerceIn(0,albumPages.lastIndex)
    val visibleGroups=if(style==1) albumPages[currentAlbumPage].groupBy { it.date }.toSortedMap() else groups
    val month=source.monthStart.substring(5,7)
    val paper=if(style==1) colors.primary.copy(alpha=.035f).compositeOver(colors.surface) else colors.surface
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(5.dp)).background(paper)
        .border(1.dp,colors.outlineVariant.copy(alpha=.5f),RoundedCornerShape(5.dp))
        .padding(horizontal=18.dp,vertical=22.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Text("EASE   /   FOOD JOURNAL",fontSize=8.sp,letterSpacing=1.5.sp,color=accent,fontWeight=FontWeight.SemiBold)
            Text(source.monthStart.take(4),fontSize=10.sp,fontFamily=FontFamily.Serif,color=faint)
        }
        Row(Modifier.fillMaxWidth().padding(top=16.dp,bottom=16.dp),verticalAlignment=Alignment.CenterVertically) {
            Text(month,fontFamily=FontFamily.Serif,fontSize=58.sp,lineHeight=64.sp,color=accent)
            Column(Modifier.weight(1f).padding(start=14.dp)) {
                Text(when(style) {1->"这一月，好好吃饭";2->"我的一月菜单";else->"把日子吃成喜欢的样子"},fontSize=16.sp,lineHeight=24.sp,fontWeight=FontWeight.Medium,color=ink,titleRole=true)
                Text(when(style) {1->"餐桌相册  /  TABLE STORIES";2->"每一餐，都值得认真记下";else->"饮食月历  /  A MONTH OF MEALS"},fontSize=8.sp,letterSpacing=.5.sp,color=faint,modifier=Modifier.padding(top=5.dp))
            }
        }
        Row(Modifier.fillMaxWidth().border(width=1.dp,color=colors.outlineVariant.copy(alpha=.5f)).padding(vertical=12.dp)) {
            listOf(Triple(groups.size.toString(),"天","有记录"),Triple(meals.toString(),"餐","认真吃饭"),Triple(Format.kcal(average),"kcal","记录日日均")).forEach { (value,unit,label) ->
                Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {
                    Row(verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(3.dp)) {
                        Text(value,fontSize=19.sp,fontFamily=FontFamily.Serif,color=ink)
                        Text(unit,fontSize=8.sp,color=faint,modifier=Modifier.padding(bottom=3.dp))
                    }
                    Text(label,fontSize=9.sp,color=faint,modifier=Modifier.padding(top=4.dp))
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        if(style==0) FoodJournalMonth(source,groups)
        else if(groups.isEmpty()) Text("留一点位置 给下一顿喜欢的饭",fontSize=12.sp,color=faint,modifier=Modifier.padding(vertical=36.dp))
        else visibleGroups.forEach { (date,records) -> FoodJournalDay(date,records,style) }
        if(style==1 && albumPages.size>1) Text("餐桌相册  ${currentAlbumPage+1} / ${albumPages.size}",fontSize=9.sp,color=faint,modifier=Modifier.padding(top=16.dp))
        Spacer(Modifier.height(20.dp))
        Canvas(Modifier.fillMaxWidth().height(1.dp)) { drawLine(accent.copy(alpha=.35f),Offset.Zero,Offset(size.width,0f),1.dp.toPx()) }
        Row(Modifier.fillMaxWidth().padding(top=12.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.Bottom) {
            Column {
                Text("日常有味 慢慢珍藏",fontSize=10.sp,color=faint)
                Text("MY LITTLE FOOD ARCHIVE",fontSize=7.sp,letterSpacing=1.2.sp,color=faint.copy(alpha=.7f),modifier=Modifier.padding(top=4.dp))
            }
            Text("Ease",fontFamily=FontFamily.Serif,fontSize=23.sp,color=accent)
        }
    }
}

@Composable
private fun FoodJournalMonth(source: ShareCardSource.FoodCalendar,groups: Map<String,List<FoodRecordEntity>>) {
    val colors=MaterialTheme.colorScheme
    val days=DateUtils.daysInMonth(source.monthStart)
    val leading=DateUtils.dayOfWeek(source.monthStart)-1
    Row(Modifier.fillMaxWidth().padding(bottom=8.dp)) {
        (1..7).forEach { day -> Text(DateUtils.weekdayName(day),Modifier.weight(1f),fontSize=9.sp,color=colors.onSurfaceVariant,textAlign=TextAlign.Center) }
    }
    repeat((leading+days+6)/7) { row ->
        Row(Modifier.fillMaxWidth()) {
            repeat(7) { col ->
                val day=row*7+col-leading+1
                val records=if(day in 1..days) groups[DateUtils.addDays(source.monthStart,day-1)].orEmpty() else emptyList()
                Column(Modifier.weight(1f).height(104.dp).padding(horizontal=1.dp,vertical=3.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    if(day in 1..days) {
                        Text(day.toString().padStart(2,'0'),fontSize=11.sp,fontFamily=FontFamily.Serif,color=if(records.isEmpty()) colors.onSurfaceVariant.copy(alpha=.65f) else colors.onSurface)
                        val meals=shareMealsOfDay(records)
                        if(records.isNotEmpty()) meals.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth().height(38.dp)) {
                                pair.forEach { (meal,foods) ->
                                    Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {
                                        Text(when(meal) {"breakfast"->"早";"lunch"->"午";"dinner"->"晚";else->"加"},fontSize=7.sp,color=colors.onSurfaceVariant)
                                        Box(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.Center) {
                                            val hero=foods.maxByOrNull { it.kcal }
                                            if(hero!=null) FoodSticker(hero.imagePath,seed=hero.id,foodName=hero.foodName,maxWidth=19.dp,maxHeight=20.dp)
                                            else Text("·",fontSize=10.sp,color=colors.outlineVariant)
                                        }
                                        if(foods.size>1) Text("+${foods.size-1}",fontSize=6.sp,color=colors.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Canvas(Modifier.fillMaxWidth().height(1.dp)) { drawLine(colors.outlineVariant.copy(alpha=.4f),Offset.Zero,Offset(size.width,0f),.5.dp.toPx()) }
    }
}

@Composable
private fun FoodJournalDay(date: String,records: List<FoodRecordEntity>,style: Int) {
    val colors=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(top=14.dp,bottom=10.dp),verticalAlignment=Alignment.CenterVertically) {
        Text(date.takeLast(2),fontSize=24.sp,color=colors.primary,titleRole=false)
        Column(Modifier.padding(start=10.dp)) {
            Text(DateUtils.display(date),fontSize=10.sp,color=colors.onSurface)
            Text("${records.map { it.mealType }.distinct().size} 餐  /  ${Format.kcal(records.sumOf { it.kcal.toDouble() }.toFloat())} kcal",fontSize=8.sp,color=colors.onSurfaceVariant)
        }
    }
    if(style==1) records.chunked(2).forEach { line ->
        Row(Modifier.fillMaxWidth().padding(bottom=12.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            line.forEach { food -> FoodAlbumCard(food,Modifier.weight(1f)) }
            repeat(2-line.size) { Spacer(Modifier.weight(1f)) }
        }
    } else records.groupBy { it.mealType }.forEach { (meal,foods) ->
        Row(Modifier.fillMaxWidth().padding(bottom=10.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(MealType.label(meal),fontSize=10.sp,color=colors.primary,modifier=Modifier.width(28.dp))
            Column(Modifier.weight(1f)) {
                foods.forEach { food ->
                    Row(Modifier.fillMaxWidth().padding(bottom=5.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text(food.foodName,fontSize=11.sp,lineHeight=18.sp,color=colors.onSurface,modifier=Modifier.weight(1f))
                        Text(Format.kcal(food.kcal),fontSize=10.sp,fontFamily=FontFamily.Serif,color=colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}


/** Every meal has its own place; additional foods remain represented by the count. */
internal fun shareMealsOfDay(records: List<FoodRecordEntity>): List<Pair<String,List<FoodRecordEntity>>> =
    MealType.all.map { meal -> meal to records.filter { if(it.mealType in MealType.all) it.mealType==meal else meal==MealType.SNACK } }

@Composable
private fun FoodAlbumCard(food: FoodRecordEntity,modifier: Modifier) {
    val colors=MaterialTheme.colorScheme
    val fontScale=LocalDensity.current.fontScale.coerceAtLeast(1f)
    Column(modifier.height((184*fontScale).dp).clip(RoundedCornerShape(12.dp)).background(colors.surface)
        .border(1.dp,colors.outlineVariant.copy(alpha=.55f),RoundedCornerShape(12.dp))
        .semantics { contentDescription="餐桌相册卡片：${food.foodName}" }.padding(12.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text(MealType.label(food.mealType),fontSize=9.sp,color=colors.primary,
                modifier=Modifier.background(colors.primary.copy(alpha=.07f),RoundedCornerShape(5.dp)).padding(horizontal=7.dp,vertical=3.dp))
        }
        Box(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.Center) {
            FoodSticker(food.imagePath,seed=food.id,foodName=food.foodName,maxWidth=106.dp,maxHeight=68.dp)
        }
        Text(food.foodName,fontSize=12.sp,lineHeight=18.sp,fontWeight=FontWeight.Medium,color=colors.onSurface,maxLines=2,overflow=TextOverflow.Ellipsis,
            modifier=Modifier.fillMaxWidth().height((36*fontScale).dp))
        Row(Modifier.fillMaxWidth().padding(top=5.dp),horizontalArrangement=Arrangement.SpaceBetween) {
            Text("${Format.kcal(food.kcal)} kcal",fontSize=10.sp,color=colors.primary)
            Text(if(food.grams>0) "${Format.grams(food.grams)}g" else "",fontSize=9.sp,color=colors.onSurfaceVariant)
        }
    }
}

internal fun foodAlbumPages(records: List<FoodRecordEntity>): List<List<FoodRecordEntity>> = records
    .sortedWith(compareBy<FoodRecordEntity> { it.date }.thenBy { MealType.all.indexOf(it.mealType) }.thenBy { it.id })
    .chunked(12).ifEmpty { listOf(emptyList()) }
