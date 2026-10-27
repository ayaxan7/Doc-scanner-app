package com.chirag.scanapp.presentation.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chirag.scanapp.R
import com.chirag.scanapp.presentation.ui.theme.PrimaryBlue

@Composable
fun BottomNavigationBar(
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 0.dp)
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(32.dp)
            )
            .clip(RoundedCornerShape(32.dp))
            .background(PrimaryBlue)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {

            // Home
            BottomNavItem(
                index = 0,
                selectedIndex = selectedIndex,
                selectedIcon = R.drawable.ic_nav_home_selected,
                unselectedIcon = R.drawable.ic_nav_home,
                label = "Home",
                onClick = onItemSelected
            )

            // Search
            BottomNavItem(
                index = 1,
                selectedIndex = selectedIndex,
                selectedIcon = R.drawable.ic_nav_search_selected,
                unselectedIcon = R.drawable.ic_nav_search,
                label = "Search",
                onClick = onItemSelected
            )

            // Folders
            BottomNavItem(
                index = 2,
                selectedIndex = selectedIndex,
                selectedIcon = R.drawable.ic_nav_folder_selected,
                unselectedIcon = R.drawable.ic_nav_folder,
                label = "Folders",
                onClick = onItemSelected
            )

            // Profile
            BottomNavItem(
                index = 3,
                selectedIndex = selectedIndex,
                selectedIcon = R.drawable.ic_nav_profile_selected,
                unselectedIcon = R.drawable.ic_nav_profile,
                label = "Profile",
                onClick = onItemSelected
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    index: Int,
    selectedIndex: Int,
    selectedIcon: Int,
    unselectedIcon: Int,
    label: String,
    onClick: (Int) -> Unit
) {
    val isSelected = selectedIndex == index

    if (isSelected) {
        // Selected state:
        // White pill + icon + label
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(25.dp))
                .background(Color.White)
                .clickable {
                    onClick(index)
                }
                .padding(
                    horizontal = 16.dp,
                    vertical = 8.dp
                )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(
                        id = selectedIcon
                    ),
                    tint = Color.Unspecified,
                    contentDescription = label,
                    modifier = Modifier.size(20.dp)
                )

                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Unspecified
                )
            }
        }
    } else {
        // Unselected state:
        // Icon only, using the colors already defined
        // inside the drawable/XML.
        IconButton(
            onClick = {
                onClick(index)
            }
        ) {
            Icon(
                painter = painterResource(
                    id = unselectedIcon
                ),
                contentDescription = label,
                modifier = Modifier.size(22.dp),
                tint = Color.Unspecified
            )
        }
    }
}
