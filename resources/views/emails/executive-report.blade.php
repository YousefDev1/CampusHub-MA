<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <title>{{ $reportTitle }}</title>
</head>
<body style="margin:0;padding:0;background-color:#f4f6f9;font-family:Arial,Helvetica,sans-serif;color:#1f2937;">
    <table width="100%" cellpadding="0" cellspacing="0" style="background-color:#f4f6f9;padding:24px 0;">
        <tr>
            <td align="center">
                <table width="640" cellpadding="0" cellspacing="0" style="background-color:#ffffff;border-radius:8px;overflow:hidden;border:1px solid #e5e7eb;">
                    @php
                        $bannerColor = match($severity) {
                            'critical' => '#b91c1c',
                            'warning' => '#d97706',
                            default => '#1e3a8a',
                        };
                    @endphp
                    <tr>
                        <td style="background-color:{{ $bannerColor }};padding:20px 24px;color:#ffffff;">
                            <div style="font-size:12px;text-transform:uppercase;letter-spacing:1px;opacity:0.9;">
                                {{ $institutionName }} &bull; {{ $scopeLabel }}
                            </div>
                            <h1 style="margin:6px 0 0;font-size:20px;font-weight:700;">{{ $reportTitle }}</h1>
                        </td>
                    </tr>

                    @if($summaryText)
                        <tr>
                            <td style="padding:18px 24px 6px;font-size:14px;line-height:1.5;color:#374151;">
                                {{ $summaryText }}
                            </td>
                        </tr>
                    @endif

                    @if(count($metrics) > 0)
                        <tr>
                            <td style="padding:16px 24px;">
                                <table width="100%" cellpadding="8" cellspacing="6">
                                    <tr>
                                        @foreach($metrics as $label => $value)
                                            <td style="background-color:#f9fafb;border:1px solid #e5e7eb;border-radius:6px;text-align:center;">
                                                <div style="font-size:11px;color:#6b7280;text-transform:uppercase;">{{ $label }}</div>
                                                <div style="font-size:18px;font-weight:700;color:#111827;margin-top:4px;">{{ $value }}</div>
                                            </td>
                                        @endforeach
                                    </tr>
                                </table>
                            </td>
                        </tr>
                    @endif

                    @foreach($sections as $section)
                        <tr>
                            <td style="padding:12px 24px;">
                                <h2 style="margin:0 0 10px;font-size:15px;color:#111827;border-bottom:1px solid #e5e7eb;padding-bottom:6px;">
                                    {{ $section['title'] }}
                                </h2>
                                @if(count($section['rows']) > 0)
                                    <table width="100%" cellpadding="6" cellspacing="0" style="border-collapse:collapse;font-size:13px;">
                                        <thead>
                                            <tr style="background-color:#f3f4f6;">
                                                @foreach($section['headers'] as $header)
                                                    <th align="left" style="border-bottom:1px solid #d1d5db;color:#374151;font-weight:600;">{{ $header }}</th>
                                                @endforeach
                                            </tr>
                                        </thead>
                                        <tbody>
                                            @foreach($section['rows'] as $row)
                                                <tr>
                                                    @foreach($row as $cell)
                                                        <td style="border-bottom:1px solid #f3f4f6;color:#4b5563;">{{ $cell }}</td>
                                                    @endforeach
                                                </tr>
                                            @endforeach
                                        </tbody>
                                    </table>
                                @else
                                    <p style="font-size:13px;color:#6b7280;margin:4px 0;">No items to report for this period.</p>
                                @endif
                            </td>
                        </tr>
                    @endforeach

                    <tr>
                        <td style="background-color:#f9fafb;padding:14px 24px;font-size:11px;color:#6b7280;border-top:1px solid #e5e7eb;">
                            Generated automatically by Campus Hub Executive Reporting &bull; {{ now()->toDateTimeString() }}
                            @if(!empty($intendedRecipient))
                                <br>Routed for: {{ $intendedRecipient }}
                            @endif
                        </td>
                    </tr>
                </table>
            </td>
        </tr>
    </table>
</body>
</html>
