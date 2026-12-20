package com.chanakya4code.sitepilot.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.chanakya4code.sitepilot.data.local.SnagTicketEntity
import com.chanakya4code.sitepilot.data.model.SignatureVerification
import com.chanakya4code.sitepilot.data.model.TicketCategory
import com.chanakya4code.sitepilot.data.model.TicketSeverity
import com.chanakya4code.sitepilot.data.model.TicketStatus
import com.chanakya4code.sitepilot.ui.i18n.LocalAppStrings
import com.chanakya4code.sitepilot.ui.theme.CardSurface
import com.chanakya4code.sitepilot.ui.theme.Forest
import com.chanakya4code.sitepilot.ui.theme.HairlineBorder
import com.chanakya4code.sitepilot.ui.theme.InkPrimary
import com.chanakya4code.sitepilot.ui.theme.InkSecondary
import com.chanakya4code.sitepilot.ui.theme.InkTertiary
import com.chanakya4code.sitepilot.ui.theme.MonoMetricStyle
import com.chanakya4code.sitepilot.ui.theme.SandstoneSubtle
import com.chanakya4code.sitepilot.ui.theme.SandstoneWell
import com.chanakya4code.sitepilot.ui.theme.Terracotta
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun TicketCard(
    ticket: SnagTicketEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val severity = TicketSeverity.fromRaw(ticket.severity)
    val status = TicketStatus.fromRaw(ticket.status)
    val category = TicketCategory.fromRaw(ticket.category)
    val accent = severityAccent(severity)
    val photoFile = ticket.photoLocalPath?.let { File(it) }?.takeIf { it.isFile }
    val timeLabel = SimpleDateFormat("HH:mm", Locale.US).format(Date(ticket.updatedAtEpochMs))

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .tactileClickable(pressedScale = 0.985f, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = CardSurface,
        shadowElevation = 2.dp,
        tonalElevation = 0.dp,
        border = androidx.compose.foundation.BorderStroke(0.85.dp, HairlineBorder)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(accent)
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(78.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SandstoneWell)
                            .border(0.75.dp, HairlineBorder, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (photoFile != null) {
                            AsyncImage(
                                model = photoFile,
                                contentDescription = ticket.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = s.noPhoto,
                                tint = InkTertiary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SeverityBadge(severity = severity)
                            CategoryPill(category = category)
                            Spacer(Modifier.weight(1f))
                            StatusPill(status = status)
                        }

                        Text(
                            text = ticket.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = InkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = InkTertiary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = ticket.locationHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.75.dp, color = HairlineBorder)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SandstoneSubtle)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (ticket.receivedViaMesh) Icons.Rounded.SyncAlt else Icons.Rounded.Smartphone,
                            contentDescription = null,
                            tint = if (ticket.receivedViaMesh) Forest else InkTertiary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (ticket.receivedViaMesh) s.meshSync else s.capturedLocally,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (ticket.receivedViaMesh) Forest else InkSecondary
                        )
                    }

                    if (ticket.compassAzimuth != null && !ticket.compassCardinal.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Explore,
                                contentDescription = null,
                                tint = Terracotta,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${ticket.compassAzimuth.roundToInt()}° ${ticket.compassCardinal}",
                                style = MonoMetricStyle,
                                color = InkSecondary
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val isVerified = ticket.signatureVerified == SignatureVerification.VERIFIED.name
                    if (isVerified) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = s.cryptographicallySigned,
                            tint = Forest,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = "${ticket.createdByUserName} · $timeLabel",
                        style = MonoMetricStyle,
                        color = InkTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
