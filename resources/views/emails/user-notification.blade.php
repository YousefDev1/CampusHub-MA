<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <title>{{ $notificationTitle }}</title>
</head>
<body style="margin:0;padding:0;background-color:#f4f6f9;font-family:Arial,Helvetica,sans-serif;color:#1f2937;">
    <table width="100%" cellpadding="0" cellspacing="0" style="background-color:#f4f6f9;padding:24px 0;">
        <tr>
            <td align="center">
                <table width="600" cellpadding="0" cellspacing="0" style="background-color:#ffffff;border-radius:10px;overflow:hidden;border:1px solid #e5e7eb;">
                    <tr>
                        <td style="background-color:#1e3a8a;padding:20px 24px;color:#ffffff;">
                            <div style="font-size:12px;text-transform:uppercase;letter-spacing:1px;opacity:0.9;">
                                {{ $institutionName }} &bull; Notification
                            </div>
                            <h1 style="margin:6px 0 0;font-size:20px;font-weight:700;">{{ $notificationTitle }}</h1>
                        </td>
                    </tr>
                    <tr>
                        <td style="padding:24px;font-size:15px;line-height:1.6;color:#374151;">
                            <p style="margin:0 0 14px;">Hello <strong>{{ $recipientName }}</strong>,</p>
                            <p style="margin:0 0 18px;background-color:#f9fafb;border-left:4px solid #1e3a8a;padding:12px 16px;border-radius:4px;">
                                {{ $notificationBody }}
                            </p>
                            @if(! empty($data))
                                <table width="100%" cellpadding="6" cellspacing="0" style="border-collapse:collapse;font-size:13px;margin-top:8px;">
                                    @foreach($data as $key => $val)
                                        <tr>
                                            <td style="border-bottom:1px solid #f3f4f6;color:#6b7280;width:40%;">{{ ucwords(str_replace('_', ' ', (string) $key)) }}</td>
                                            <td style="border-bottom:1px solid #f3f4f6;color:#111827;font-weight:600;">{{ is_scalar($val) ? (string) $val : json_encode($val) }}</td>
                                        </tr>
                                    @endforeach
                                </table>
                            @endif
                        </td>
                    </tr>
                    <tr>
                        <td style="background-color:#f9fafb;padding:14px 24px;font-size:12px;color:#6b7280;border-top:1px solid #e5e7eb;">
                            This is an automated notification from {{ $institutionName }}. You can manage notification preferences inside the app.
                        </td>
                    </tr>
                </table>
            </td>
        </tr>
    </table>
</body>
</html>
