package com.healthdiary.app.ui.components

import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Shared list defaults for all pages, without an extra layout layer. */
@Composable
fun EaseLazyColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    reverseLayout: Boolean = false,
    verticalArrangement: Arrangement.Vertical = if (reverseLayout) Arrangement.Bottom else Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    flingBehavior: FlingBehavior = rememberQuickFlingBehavior(),
    userScrollEnabled: Boolean = true,
    content: LazyListScope.() -> Unit
) = androidx.compose.foundation.lazy.LazyColumn(modifier,state,contentPadding,reverseLayout,
    verticalArrangement,horizontalAlignment,flingBehavior,userScrollEnabled,content=content)

@Composable
fun EaseLazyRow(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    reverseLayout: Boolean = false,
    horizontalArrangement: Arrangement.Horizontal = if (reverseLayout) Arrangement.End else Arrangement.Start,
    verticalAlignment: Alignment.Vertical = Alignment.Top,
    flingBehavior: FlingBehavior = rememberQuickFlingBehavior(),
    userScrollEnabled: Boolean = true,
    content: LazyListScope.() -> Unit
) = androidx.compose.foundation.lazy.LazyRow(modifier,state,contentPadding,reverseLayout,
    horizontalArrangement,verticalAlignment,flingBehavior,userScrollEnabled,content=content)

@Composable
fun EaseLazyVerticalGrid(
    columns: androidx.compose.foundation.lazy.grid.GridCells,
    modifier: Modifier = Modifier,
    state: androidx.compose.foundation.lazy.grid.LazyGridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    reverseLayout: Boolean = false,
    verticalArrangement: Arrangement.Vertical = if (reverseLayout) Arrangement.Bottom else Arrangement.Top,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    flingBehavior: FlingBehavior = rememberQuickFlingBehavior(),
    userScrollEnabled: Boolean = true,
    content: androidx.compose.foundation.lazy.grid.LazyGridScope.() -> Unit
) = androidx.compose.foundation.lazy.grid.LazyVerticalGrid(columns=columns,modifier=modifier,state=state,
    contentPadding=contentPadding,reverseLayout=reverseLayout,verticalArrangement=verticalArrangement,
    horizontalArrangement=horizontalArrangement,flingBehavior=flingBehavior,userScrollEnabled=userScrollEnabled,content=content)
