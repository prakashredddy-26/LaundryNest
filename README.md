# LaundryNest

**LaundryNest** is a hostel laundry management app for universities, built with **Kotlin, Jetpack Compose (Material 3) and Firebase**. It replaces the paper carbon-copy token and the WhatsApp "clothes are back" message with QR codes, digital tokens, live tracking and personal messages.

## The problem it solves
Students hand over clothes at their hostel's laundry room on fixed days for each block. With paper tokens, students cannot see where their clothes are, staff waste time writing tokens and typing roll numbers, queues build up, and there is no record for missing items or complaints.

## How it works
1. A student shows the **QR code** on their Profile tab.
2. Hostel staff **scan it**, choose the clothes received, and create a **digital token**.
3. The student instantly gets a **personal message** with the token, the items, the staff member's name and the expected return dates.
4. Staff move the token through **Submitted, In laundry, Returned to hostel and Collected**, and the student sees every step live.

## Three roles
- **Student** (100 sample students: 55 boys in Boys Hostel 1 to 12, 45 girls in Girls Hostel 1 to 10). Registration numbers start with 123/124 for boys and 125/126 for girls.
- **Hostel staff** (22 sample staff, one for each hostel). Each sees and serves only their own hostel.
- **Admin** (one for the whole university) with full access to every hostel, student and staff member.

## Student features
- Home with today's drop-off status, next drop-off date, latest announcement, "your clothes are back" banner and active orders with a tracking timeline.
- Block schedule: Block A on Monday and Thursday, Block B on Tuesday and Friday, Block C on Wednesday and Saturday. Sunday is closed.
- Tokens list with items, dates and status, plus **Report a problem** for missing, wrong or damaged clothes, and a list of the student's complaints.
- **Personal QR code** on the Profile tab.
- **Bell icon with unread count** for personal messages, plus an Alerts tab.
- Phone notifications for new messages and announcements.
- Side menu: Ask LaundryNest (AI), Calendar, Announcements, Rules and FAQ, Contact laundry office (call button), Send feedback (star rating), Change password, About, and Log out with a confirmation.

## Staff features
- **Today:** welcome card, the block accepted today, quick buttons and number tiles (submitted today, waiting to go out, in laundry, ready for pickup, open complaints).
- **New token:** scan the student's QR code (or type the number), check the student's name, hostel, block and room, choose the clothes from a **boys' or girls' clothes list**, and create the token. The counts reset for every new student, and a "Scan next student" button speeds up queues.
- **Tokens:** search, filter by status, one-tap next step (Send to laundry, Mark returned to hostel, Mark collected) and **Send all new tokens to laundry**.
- **Complaints:** review and **Mark resolved**, and the student is told automatically.
- Post and delete **announcements**, read **student feedback** with the average rating, and use the **AI assistant** and a work-focused **calendar**.

## Admin features
- **Overview** with totals for students, staff, tokens and complaints.
- **Users:** add a student or staff member, search, **Reset password** (for forgotten passwords) and **Remove** a user.
- **Import students** and **Import hostel staff** with one button each, and **Reset all student data** to start fresh.
- Sees all tokens and complaints of every hostel, can create tokens as an exception, posts announcements, reads feedback, and uses the AI assistant and calendar.

## Rules the app enforces
- Staff can only create a token for a student whose **block is scheduled today** (the admin can make an exception).
- Staff can only serve students of **their own hostel**.
- **3 to 10 items** per token, and **one token per student per day**.
- Clothes come back in about **3 to 6 days**, and the expected dates are shown to the student.

## Also included
- **AI assistant** (Google Gemini through Firebase AI Logic) for students, staff and admin. It answers any question, replies in English, Hindi or Punjabi, and knows the user's laundry details.
- **Calendar** with any month, and the drop-off schedule coloured for this week and next week only.
- **Announcements**, **complaints**, **feedback**, and **Rules and FAQ**.
- A modern teal design with **light and dark mode**, a side menu and bottom tabs.

## Technology
Kotlin, Jetpack Compose, Material 3, MVVM with StateFlow, Firebase Authentication, Cloud Firestore with role-based security rules, Firebase AI Logic (Gemini), ML Kit code scanner, ZXing and Android notifications. Minimum SDK 26.

## Screenshots

<img width="220" alt="splash screen" src="https://github.com/user-attachments/assets/f534bd2f-bf60-4caa-b3d6-659bcb88abb6" />
<img width="220" alt="Login" src="https://github.com/user-attachments/assets/54ab120a-d3b5-47a9-be2d-c68c9e0bd66e" />
<img width="220" alt="StudentDashboard1" src="https://github.com/user-attachments/assets/c4522a3a-306c-42cf-8584-6d04a383410a" />
<img width="220" alt="StudentDashboard2" src="https://github.com/user-attachments/assets/fb866edb-60f1-48e4-bd74-5d4e453dcce5" />
<img width="220" alt="StudentDashboard3" src="https://github.com/user-attachments/assets/1b9c3b55-0fb5-43e4-8d4e-944eba339b63" />
<img width="220" alt="StudentProfile" src="https://github.com/user-attachments/assets/d86f984b-7042-407b-bbf8-41e2f80a7825" />
<img width="220" alt="StudentDashboard4" src="https://github.com/user-attachments/assets/9271aaa6-058d-4d12-a537-d79fc9723352" />
<img width="220" alt="StaffDashboard1" src="https://github.com/user-attachments/assets/8e8f5e93-0a9e-4d9c-ac8f-027318d0f0db" />
<img width="220" alt="TokenCreationScreen" src="https://github.com/user-attachments/assets/9bfd6431-f00c-407c-affa-ab2104136f0c" />
<img width="220" alt="ClothesCollection" src="https://github.com/user-attachments/assets/8c4bb400-e35c-4c6d-83a8-7d8a2caa00df" />
<img width="220" alt="S4" src="https://github.com/user-attachments/assets/c4f9a41c-5f13-4fad-a521-ce81c5d217c8" />
<img width="220" alt="Calender" src="https://github.com/user-attachments/assets/8e7ec4fd-fdb9-4ec9-a089-a338fd3afd9e" />
<img width="220" alt="AnnouncementScreen" src="https://github.com/user-attachments/assets/df7dd38c-c95f-4c5b-9e46-35592a791a57" />
<img width="220" alt="AI_Chatbot" src="https://github.com/user-attachments/assets/42c63fd6-859f-434b-9be7-72edd238ec70" />
<img width="220" alt="AI_Chatbot1" src="https://github.com/user-attachments/assets/311030cd-8e5a-46b8-8c02-389912072f9c" />
