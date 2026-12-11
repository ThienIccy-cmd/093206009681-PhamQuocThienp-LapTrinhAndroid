package com.example.uthtodo.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.uthtodo.auth.AuthManager
import com.example.uthtodo.auth.GoogleSignInHelper
import com.example.uthtodo.components.GoogleLogoIcon
import com.example.uthtodo.components.TaskColors
import com.example.uthtodo.model.TodoRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    onNavigateBack: () -> Unit,
    onLogoutSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }
    val user = TodoRepository.currentUser.value

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TaskColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Thanh tiêu đề đơn giản
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            IconButton(
                onClick = onNavigateBack,
                enabled = !isLoading,
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Quay lại",
                    tint = TaskColors.Ink
                )
            }

            Text(
                text = "Hồ sơ cá nhân",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TaskColors.Ink,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Thẻ thông tin người dùng tối giản
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = TaskColors.Card),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Avatar
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(TaskColors.StudyBg)
                        .border(1.dp, TaskColors.Blue.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = user.initial,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = TaskColors.Blue
                    )
                    if (user.photoUrl != null) {
                        AsyncImage(
                            model = user.photoUrl,
                            contentDescription = "Ảnh đại diện của ${user.name}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Tên hiển thị
                Text(
                    text = user.name,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TaskColors.Ink
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Email hoặc trạng thái khách
                Text(
                    text = user.email ?: "Tài khoản khách (Guest)",
                    fontSize = 14.sp,
                    color = TaskColors.Grey
                )

                Spacer(modifier = Modifier.height(20.dp))
                HorizontalDivider(color = TaskColors.Line)
                Spacer(modifier = Modifier.height(16.dp))

                // Thông tin tài khoản ngắn gọn
                ProfileInfoRow(
                    label = "Loại tài khoản",
                    value = if (user.isGoogleLinked) "Google" else "Khách"
                )
                Spacer(modifier = Modifier.height(10.dp))
                ProfileInfoRow(
                    label = "Mã người dùng",
                    value = if (user.uid.length > 12) "${user.uid.take(12)}..." else user.uid.ifBlank { "—" }
                )

                // Nút liên kết Google nếu đang là tài khoản khách
                if (!user.isGoogleLinked) {
                    Spacer(modifier = Modifier.height(18.dp))
                    OutlinedButton(
                        onClick = {
                            isLoading = true
                            scope.launch {
                                try {
                                    GoogleSignInHelper.signIn(context, linkAnonymous = true)
                                    Toast.makeText(context, "Liên kết Google thành công!", Toast.LENGTH_SHORT).show()
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: Exception) {
                                    Toast.makeText(context, AuthManager.errorMessage(error), Toast.LENGTH_LONG).show()
                                } finally {
                                    isLoading = false
                                }
                            }
                        },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        GoogleLogoIcon(size = 16)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Liên kết tài khoản Google",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = TaskColors.Ink
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Nút Đăng xuất đơn giản
        Button(
            onClick = {
                isLoading = true
                scope.launch {
                    try {
                        AuthManager.signOut(context)
                        Toast.makeText(context, "Đã đăng xuất", Toast.LENGTH_SHORT).show()
                        onLogoutSuccess()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Toast.makeText(context, "Không thể đăng xuất. Vui lòng thử lại.", Toast.LENGTH_LONG).show()
                    } finally {
                        isLoading = false
                    }
                }
            },
            enabled = !isLoading,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = TaskColors.Red.copy(alpha = 0.16f),
                contentColor = TaskColors.Red
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = TaskColors.Red
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = "Đăng xuất",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Đăng xuất",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun ProfileInfoRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = TaskColors.Grey
        )
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = TaskColors.Ink
        )
    }
}
