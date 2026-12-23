/**
 * Generates real downloadable sample invoice files (PDF & PNG) for testing OCR upload.
 * Matches the original Android InvoiceOcrProcessor sample invoice without auto-filling forms.
 */
export function downloadSampleInvoicePng(): void {
  const canvas = document.createElement('canvas');
  canvas.width = 892;
  canvas.height = 1263;
  const ctx = canvas.getContext('2d');
  if (!ctx) return;

  const s = 892 / 595;
  ctx.scale(s, s);
  ctx.fillStyle = '#ffffff';
  ctx.fillRect(0, 0, 595, 842);

  ctx.fillStyle = '#000000';
  ctx.font = 'bold 24px sans-serif';
  ctx.fillText('NETFLIX INTERNATIONAL B.V.', 48, 96);

  ctx.fillStyle = '#1f2937';
  ctx.font = '18px sans-serif';
  ctx.fillText('Abonelik Faturasi (Ornek)', 48, 134);

  ctx.strokeStyle = '#d1d5db';
  ctx.lineWidth = 1.5;
  ctx.beginPath();
  ctx.moveTo(48, 160);
  ctx.lineTo(547, 160);
  ctx.stroke();

  ctx.fillText('Fatura Tarihi: 15.12.2026', 48, 214);
  ctx.fillText('Plan: Standart Aylik Plan', 48, 254);
  ctx.fillText('Fatura No: NF-2026-1215', 48, 294);

  ctx.beginPath();
  ctx.moveTo(48, 336);
  ctx.lineTo(547, 336);
  ctx.stroke();

  ctx.fillText('Ara Toplam: 249,92 TL', 48, 388);
  ctx.fillText('KDV %20: 49,98 TL', 48, 426);

  ctx.beginPath();
  ctx.moveTo(48, 456);
  ctx.lineTo(547, 456);
  ctx.stroke();

  ctx.fillStyle = '#000000';
  ctx.font = 'bold 22px sans-serif';
  ctx.fillText('Genel Toplam: 299,90 TL', 48, 506);

  canvas.toBlob((blob) => {
    if (!blob) return;
    triggerDownload(blob, 'ornek_fatura.png');
  }, 'image/png');
}

export function downloadSampleInvoicePdf(): void {
  const lines = [
    'BT',
    '/F2 18 Tf 48 760 Td (NETFLIX INTERNATIONAL B.V.) Tj',
    '/F1 13 Tf 0 -28 Td (Abonelik Faturasi \\(Ornek\\)) Tj',
    '0 -42 Td (Fatura Tarihi: 15.12.2026) Tj',
    '0 -26 Td (Plan: Standart Aylik Plan) Tj',
    '0 -26 Td (Fatura No: NF-2026-1215) Tj',
    '0 -44 Td (Ara Toplam: 249,92 TL) Tj',
    '0 -26 Td (KDV %20: 49,98 TL) Tj',
    '/F2 16 Tf 0 -40 Td (Genel Toplam: 299,90 TL) Tj',
    'ET',
  ].join('\n');

  const objects: string[] = [
    '1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj',
    '2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj',
    '3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R /F2 5 0 R >> >> /Contents 6 0 R >> endobj',
    '4 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj',
    '5 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold >> endobj',
    `6 0 obj << /Length ${lines.length} >> stream\n${lines}\nendstream endobj`,
  ];

  let pdf = '%PDF-1.4\n';
  const offsets: number[] = [0];
  for (const obj of objects) {
    offsets.push(pdf.length);
    pdf += `${obj}\n`;
  }
  const xrefPos = pdf.length;
  pdf += `xref\n0 ${objects.length + 1}\n`;
  pdf += '0000000000 65535 f \n';
  for (let i = 1; i < offsets.length; i += 1) {
    pdf += `${String(offsets[i]).padStart(10, '0')} 00000 n \n`;
  }
  pdf += `trailer << /Size ${objects.length + 1} /Root 1 0 R >>\nstartxref\n${xrefPos}\n%%EOF`;

  const blob = new Blob([pdf], { type: 'application/pdf' });
  triggerDownload(blob, 'ornek_fatura.pdf');
}

function triggerDownload(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}
