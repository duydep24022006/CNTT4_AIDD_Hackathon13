
### 4.1 q=bui
```shell
curl.exe -s -X GET http://localhost:8080/api/bookings?q=bui
```
```text
{"bookings":[{"id":8,"zone":{"id":3,"name":"Quiet Room 1","zoneType":"QUIET","seatCount":2,"dailyRate":150000,"deposit":400000},"customerName":"Bui Thanh Mai","startDate":"2026-12-12","endDate":"2026-12-15","bookingFee":600000,"deposit":400000,"status":"ACTIVE","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},{"id":22,"zone":{"id":2,"name":"Open Hall B","zoneType":"OPEN","seatCount":3,"dailyRate":100000,"deposit":200000},"customerName":"Bui Thanh Mai","startDate":"2026-11-16","endDate":"2026-11-18","bookingFee":300000,"deposit":200000,"status":"COMPLETED","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":200000,"extraCharge":0,"checkoutDate":"2026-11-18"}]}
HTTP 200
```

### 4.1 q=' Ly '
```shell
curl.exe -s -X GET http://localhost:8080/api/bookings?q=%20%20Ly%20
```
```text
{"bookings":[{"id":11,"zone":{"id":4,"name":"Quiet Room 2","zoneType":"QUIET","seatCount":2,"dailyRate":180000,"deposit":500000},"customerName":"Ly Hoang Yen","startDate":"2026-12-16","endDate":"2026-12-19","bookingFee":720000,"deposit":500000,"status":"RESERVED","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},{"id":12,"zone":{"id":4,"name":"Quiet Room 2","zoneType":"QUIET","seatCount":2,"dailyRate":180000,"deposit":500000},"customerName":"Ly Hoang Yen","startDate":"2026-12-20","endDate":"2026-12-31","bookingFee":2160000,"deposit":500000,"status":"CANCELLED","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null}]}
HTTP 200
```

### 4.1 zoneType=QUIET&status=ACTIVE
```shell
curl.exe -s -X GET http://localhost:8080/api/bookings?zoneType=QUIET&status=ACTIVE
```
```text
{"bookings":[{"id":6,"zone":{"id":4,"name":"Quiet Room 2","zoneType":"QUIET","seatCount":2,"dailyRate":180000,"deposit":500000},"customerName":"Hoang Duc Anh","startDate":"2026-12-01","endDate":"2026-12-10","bookingFee":1800000,"deposit":500000,"status":"ACTIVE","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},{"id":8,"zone":{"id":3,"name":"Quiet Room 1","zoneType":"QUIET","seatCount":2,"dailyRate":150000,"deposit":400000},"customerName":"Bui Thanh Mai","startDate":"2026-12-12","endDate":"2026-12-15","bookingFee":600000,"deposit":400000,"status":"ACTIVE","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null}]}
HTTP 200
```

### 4.1 zoneType=VIP (400)
```shell
curl.exe -s -X GET http://localhost:8080/api/bookings?zoneType=VIP
```
```text
{"error":"Invalid zoneType filter"}
HTTP 400
```

### 4.1 checkin 999 (404)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/999/checkin
```
```text
{"error":"Booking not found"}
HTTP 404
```

### 4.1 checkin 4 future (409)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/4/checkin
```
```text
{"error":"Check-in is only allowed within the booking period"}
HTTP 409
```

### 4.1 checkin 21 expired (409)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/21/checkin
```
```text
{"error":"Check-in is only allowed within the booking period"}
HTTP 409
```

### 4.1 checkin 3 already ACTIVE (409)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/3/checkin
```
```text
{"error":"Only RESERVED bookings can be checked in"}
HTTP 409
```

### 4.1 checkin 1 success
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/1/checkin
```
```text
{"booking":{"id":1,"zone":{"id":1,"name":"Open Hall A","zoneType":"OPEN","seatCount":4,"dailyRate":120000,"deposit":300000},"customerName":"Nguyen Minh Anh","startDate":"2026-12-15","endDate":"2026-12-19","bookingFee":600000,"deposit":300000,"status":"ACTIVE","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null}}
HTTP 200
```

### 4.2 extend 8 +3 (ends today, 1-5 days)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/8/extend -H 'Content-Type: application/json' -d '{"extraDays":3}'
```
```text
{"fee":450000,"history":[{"id":1,"bookingId":8,"oldEndDate":"2026-12-15","newEndDate":"2026-12-18","extraDays":3,"fee":450000,"extendedAt":"2026-12-15"}],"booking":{"id":8,"zone":{"id":3,"name":"Quiet Room 1","zoneType":"QUIET","seatCount":2,"dailyRate":150000,"deposit":400000},"customerName":"Bui Thanh Mai","startDate":"2026-12-12","endDate":"2026-12-18","bookingFee":600000,"deposit":400000,"status":"ACTIVE","extensionCount":1,"extensionFee":450000,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null}}
HTTP 200
```

### 4.2 extend 10 +8 (710000)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/10/extend -H 'Content-Type: application/json' -d '{"extraDays":8}'
```
```text
{"fee":710000,"history":[{"id":2,"bookingId":10,"oldEndDate":"2026-12-20","newEndDate":"2026-12-28","extraDays":8,"fee":710000,"extendedAt":"2026-12-15"}],"booking":{"id":10,"zone":{"id":2,"name":"Open Hall B","zoneType":"OPEN","seatCount":3,"dailyRate":100000,"deposit":200000},"customerName":"Ngo Bao Chau","startDate":"2026-12-14","endDate":"2026-12-28","bookingFee":700000,"deposit":200000,"status":"ACTIVE","extensionCount":1,"extensionFee":710000,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null}}
HTTP 200
```

### 4.2 zones dailyRate unchanged
```shell
curl.exe -s -X GET http://localhost:8080/api/zones
```
```text
{"zones":[{"id":1,"name":"Open Hall A","zoneType":"OPEN","seatCount":4,"dailyRate":120000,"deposit":300000},{"id":2,"name":"Open Hall B","zoneType":"OPEN","seatCount":3,"dailyRate":100000,"deposit":200000},{"id":3,"name":"Quiet Room 1","zoneType":"QUIET","seatCount":2,"dailyRate":150000,"deposit":400000},{"id":4,"name":"Quiet Room 2","zoneType":"QUIET","seatCount":2,"dailyRate":180000,"deposit":500000},{"id":5,"name":"Private Booth 1","zoneType":"PRIVATE","seatCount":1,"dailyRate":300000,"deposit":800000},{"id":6,"name":"Private Booth 2","zoneType":"PRIVATE","seatCount":1,"dailyRate":250000,"deposit":600000}]}
HTTP 200
```

### 4.2 extend 1 +6 (21 days, 409)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/1/extend -H 'Content-Type: application/json' -d '{"extraDays":6}'
```
```text
{"error":"Customer total held days across RESERVED and ACTIVE bookings cannot exceed 20"}
HTTP 409
```

### 4.2 extend 1 +5 (exactly 20, 200)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/1/extend -H 'Content-Type: application/json' -d '{"extraDays":5}'
```
```text
{"fee":600000,"history":[{"id":3,"bookingId":1,"oldEndDate":"2026-12-19","newEndDate":"2026-12-24","extraDays":5,"fee":600000,"extendedAt":"2026-12-15"}],"booking":{"id":1,"zone":{"id":1,"name":"Open Hall A","zoneType":"OPEN","seatCount":4,"dailyRate":120000,"deposit":300000},"customerName":"Nguyen Minh Anh","startDate":"2026-12-15","endDate":"2026-12-24","bookingFee":600000,"deposit":300000,"status":"ACTIVE","extensionCount":1,"extensionFee":600000,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null}}
HTTP 200
```

### 4.2 extend 11 +8 (cancelled #12 ignored, 200)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/11/extend -H 'Content-Type: application/json' -d '{"extraDays":8}'
```
```text
{"fee":1278000,"history":[{"id":4,"bookingId":11,"oldEndDate":"2026-12-19","newEndDate":"2026-12-27","extraDays":8,"fee":1278000,"extendedAt":"2026-12-15"}],"booking":{"id":11,"zone":{"id":4,"name":"Quiet Room 2","zoneType":"QUIET","seatCount":2,"dailyRate":180000,"deposit":500000},"customerName":"Ly Hoang Yen","startDate":"2026-12-16","endDate":"2026-12-27","bookingFee":720000,"deposit":500000,"status":"RESERVED","extensionCount":1,"extensionFee":1278000,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null}}
HTTP 200
```

### 4.2 extend 9 4th time (409)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/9/extend -H 'Content-Type: application/json' -d '{"extraDays":1}'
```
```text
{"error":"A booking can be extended at most 3 times"}
HTTP 409
```

### 4.2 extend 2 extraDays=0 (400)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/2/extend -H 'Content-Type: application/json' -d '{"extraDays":0}'
```
```text
{"error":"extraDays must be an integer between 1 and 10"}
HTTP 400
```

### 4.2 extend 2 extraDays=2.5 (400)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/2/extend -H 'Content-Type: application/json' -d '{"extraDays":2.5}'
```
```text
{"error":"extraDays must be an integer between 1 and 10"}
HTTP 400
```

### 4.2 extend 2 extraDays=string (400)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/2/extend -H 'Content-Type: application/json' -d '{"extraDays":"3"}'
```
```text
{"error":"extraDays must be an integer between 1 and 10"}
HTTP 400
```

### 4.2 extend 2 extraDays=11 (400)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/2/extend -H 'Content-Type: application/json' -d '{"extraDays":11}'
```
```text
{"error":"extraDays must be an integer between 1 and 10"}
HTTP 400
```

### 4.2 extend 999 (404)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/999/extend -H 'Content-Type: application/json' -d '{"extraDays":1}'
```
```text
{"error":"Booking not found"}
HTTP 404
```

### 4.2 extend 12 CANCELLED (409)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/12/extend -H 'Content-Type: application/json' -d '{"extraDays":1}'
```
```text
{"error":"Only RESERVED or ACTIVE bookings can be extended"}
HTTP 409
```

### 4.2 extend 5 overdue (409)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/5/extend -H 'Content-Type: application/json' -d '{"extraDays":2}'
```
```text
{"error":"Overdue bookings cannot be extended; please check out"}
HTTP 409
```

### 4.2 history 10
```shell
curl.exe -s -X GET http://localhost:8080/api/bookings/10/extensions
```
```text
{"bookingId":10,"history":[{"id":2,"bookingId":10,"oldEndDate":"2026-12-20","newEndDate":"2026-12-28","extraDays":8,"fee":710000,"extendedAt":"2026-12-15"}]}
HTTP 200
```

### 4.3 ADR-0001 extend 3 +2 full day 12-18 (409)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/3/extend -H 'Content-Type: application/json' -d '{"extraDays":2}'
```
```text
{"error":"Zone has no available seat on one or more extended days"}
HTTP 409
```

### 4.3 ADR-0001 extend 3 +1 free day (200)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/3/extend -H 'Content-Type: application/json' -d '{"extraDays":1}'
```
```text
{"fee":300000,"history":[{"id":5,"bookingId":3,"oldEndDate":"2026-12-16","newEndDate":"2026-12-17","extraDays":1,"fee":300000,"extendedAt":"2026-12-15"}],"booking":{"id":3,"zone":{"id":5,"name":"Private Booth 1","zoneType":"PRIVATE","seatCount":1,"dailyRate":300000,"deposit":800000},"customerName":"Pham Gia Huy","startDate":"2026-12-10","endDate":"2026-12-17","bookingFee":2100000,"deposit":800000,"status":"ACTIVE","extensionCount":1,"extensionFee":300000,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null}}
HTTP 200
```

### 4.3 checkout 999 (404)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/999/checkout -H 'Content-Type: application/json' -d '{"cardReturned":true}'
```
```text
{"error":"Booking not found"}
HTTP 404
```

### 4.3 checkout 5 missing cardReturned (400)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/5/checkout -H 'Content-Type: application/json' -d '{}'
```
```text
{"error":"cardReturned is required and must be true or false"}
HTTP 400
```

### 4.3 checkout 5 cardReturned=abc (400)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/5/checkout -H 'Content-Type: application/json' -d '{"cardReturned":"abc"}'
```
```text
{"error":"cardReturned is required and must be true or false"}
HTTP 400
```

### 4.3 checkout 2 RESERVED (409)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/2/checkout -H 'Content-Type: application/json' -d '{"cardReturned":true}'
```
```text
{"error":"Only ACTIVE bookings can be checked out"}
HTTP 409
```

### 4.3 checkout 5 overdue 1 day, card returned
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/5/checkout -H 'Content-Type: application/json' -d '{"cardReturned":true}'
```
```text
{"booking":{"id":5,"zone":{"id":2,"name":"Open Hall B","zoneType":"OPEN","seatCount":3,"dailyRate":100000,"deposit":200000},"customerName":"Vo Lan Chi","startDate":"2026-12-08","endDate":"2026-12-14","bookingFee":700000,"deposit":200000,"status":"COMPLETED","extensionCount":0,"extensionFee":0,"overstayFee":100000,"cardFee":0,"refundAmount":100000,"extraCharge":0,"checkoutDate":"2026-12-15"}}
HTTP 200
```

### 4.3 checkout 6 overdue 5 days capped 3, lost card
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/6/checkout -H 'Content-Type: application/json' -d '{"cardReturned":false}'
```
```text
{"booking":{"id":6,"zone":{"id":4,"name":"Quiet Room 2","zoneType":"QUIET","seatCount":2,"dailyRate":180000,"deposit":500000},"customerName":"Hoang Duc Anh","startDate":"2026-12-01","endDate":"2026-12-10","bookingFee":1800000,"deposit":500000,"status":"COMPLETED","extensionCount":0,"extensionFee":0,"overstayFee":540000,"cardFee":200000,"refundAmount":0,"extraCharge":240000,"checkoutDate":"2026-12-15"}}
HTTP 200
```

### 4.3 checkout 8 lost card (extended to 12-18, no overstay)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/8/checkout -H 'Content-Type: application/json' -d '{"cardReturned":false}'
```
```text
{"booking":{"id":8,"zone":{"id":3,"name":"Quiet Room 1","zoneType":"QUIET","seatCount":2,"dailyRate":150000,"deposit":400000},"customerName":"Bui Thanh Mai","startDate":"2026-12-12","endDate":"2026-12-18","bookingFee":600000,"deposit":400000,"status":"COMPLETED","extensionCount":1,"extensionFee":450000,"overstayFee":0,"cardFee":200000,"refundAmount":200000,"extraCharge":0,"checkoutDate":"2026-12-15"}}
HTTP 200
```

### 4.3 checkout 3 early (extended to 12-17)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/3/checkout -H 'Content-Type: application/json' -d '{"cardReturned":true}'
```
```text
{"booking":{"id":3,"zone":{"id":5,"name":"Private Booth 1","zoneType":"PRIVATE","seatCount":1,"dailyRate":300000,"deposit":800000},"customerName":"Pham Gia Huy","startDate":"2026-12-10","endDate":"2026-12-17","bookingFee":2100000,"deposit":800000,"status":"COMPLETED","extensionCount":1,"extensionFee":300000,"overstayFee":0,"cardFee":0,"refundAmount":800000,"extraCharge":0,"checkoutDate":"2026-12-15"}}
HTTP 200
```

### 4.3 extend 5 after COMPLETED (409)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/5/extend -H 'Content-Type: application/json' -d '{"extraDays":1}'
```
```text
{"error":"Only RESERVED or ACTIVE bookings can be extended"}
HTTP 409
```

### 4.3 checkin 5 after COMPLETED (409)
```shell
curl.exe -s -X POST http://localhost:8080/api/bookings/5/checkin
```
```text
{"error":"Only RESERVED bookings can be checked in"}
HTTP 409
```

### 4.3 report 2026-11
```shell
curl.exe -s -X GET http://localhost:8080/api/reports/monthly?month=2026-11
```
```text
{"month":"2026-11","groups":[{"zoneType":"OPEN","bookingCount":2,"revenue":1340000},{"zoneType":"QUIET","bookingCount":1,"revenue":750000},{"zoneType":"PRIVATE","bookingCount":1,"revenue":2100000}],"totalBookings":4,"totalRevenue":4190000}
HTTP 200
```

### 4.3 report 2026-12
```shell
curl.exe -s -X GET http://localhost:8080/api/reports/monthly?month=2026-12
```
```text
{"month":"2026-12","groups":[{"zoneType":"OPEN","bookingCount":2,"revenue":1300000},{"zoneType":"QUIET","bookingCount":3,"revenue":4840000},{"zoneType":"PRIVATE","bookingCount":2,"revenue":4400000}],"totalBookings":7,"totalRevenue":10540000}
HTTP 200
```

### 4.3 report 2026-13 (400)
```shell
curl.exe -s -X GET http://localhost:8080/api/reports/monthly?month=2026-13
```
```text
{"error":"month is not a valid calendar month"}
HTTP 400
```

### 4.3 report missing month (400)
```shell
curl.exe -s -X GET http://localhost:8080/api/reports/monthly
```
```text
{"error":"month must match YYYY-MM format"}
HTTP 400
```

