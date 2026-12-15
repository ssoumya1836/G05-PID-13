-- ============================================================
-- NEXUS CAMPUS — Chitkara University Clubs & Activities Seed
-- Relational Database Seed for MySQL & JDBC Architecture
-- ============================================================
USE nexus;

-- 1. Insert Chitkara University Clubs (10 OSA and 10 OSL)
-- OSA (Office of Student Affairs) Clubs
INSERT INTO clubs (name, category, description, source) VALUES 
('C2S2 DHWANI CLUB', 'Music & Vocal', 'Soulful musical performances, vocal training, and band collaborations.', 'OSA'),
('C2S2 THE BHANGRA REGIMENT CLUB', 'Punjab Folk Dance', 'Preserving Punjab rich folk culture through energetic Bhangra performances.', 'OSA'),
('C2S2 CUSTODY CLUB', 'Hip Hop & Urban Dance', 'Urban street dance, freestyle battles, breaking, and choreography showcases.', 'OSA'),
('C2S2 NATRAJ CLUB', 'Classical Dance', 'India classical and semi-classical dance traditions including Kathak and Bharatanatyam.', 'OSA'),
('C2S2 NATSAMRAT CLUB', 'Theatre & Acting', 'Stage theatre, street plays, voice modulation, and dramatic performances.', 'OSA'),
('C2S2 PANACHE CLUB', 'Modelling & Fashion', 'Fashion choreography, styling, runway grooming, and personality development.', 'OSA'),
('C2S2 REFLECTION CLUB', 'Fine Arts & Craft', 'Fine arts, live sketching, campus installations, and handicraft design.', 'OSA'),
('ALGOSORT CLUB', 'DSA & Coding', 'Problem-solving, competitive coding, algorithms, and technical mastery.', 'OSA'),
('AKSHAR CLUB', 'Writing & Literature', 'Creative writing, poetry, spoken word, and literary journalism.', 'OSA'),
('CAMRAY CLUB', 'Film Appreciation', 'Cinematography, short filmmaking, editing, and screen appreciation.', 'OSA')
ON DUPLICATE KEY UPDATE category=VALUES(category), description=VALUES(description), source=VALUES(source);

-- OSL (Office of Student Life) Clubs
INSERT INTO clubs (name, category, description, source) VALUES 
('Code2Chill', 'Technical & Development', 'Software development, hackathons, open source, and innovative projects.', 'OSL'),
('Nexera A.I', 'Artificial Intelligence', 'Machine learning, AI agents, practical coding, and intelligent systems.', 'OSL'),
('Chitkara MUN Society', 'Leadership & Diplomacy', 'Model United Nations diplomacy, debating, and international relations.', 'OSL'),
('Chitkara Research Club', 'Research & Innovation', 'Student research initiatives, paper publications, and innovation challenges.', 'OSL'),
('DGIT SQUAD', 'Esports & Gaming', 'Collegiate esports tournaments, competitive gaming, and streaming.', 'OSL'),
('Athletica Club', 'Sports & Athletics', 'Campus athletic competitions, physical fitness, and team sports.', 'OSL'),
('Colour Canvas', 'Arts & Design', 'Creative painting, digital arts, visual storytelling, and exhibitions.', 'OSL'),
('Mind Clash', 'Quiz & Intellectual', 'Trivia, collegiate quiz bowls, general knowledge, and strategic problem-solving.', 'OSL'),
('The Chitkara Press', 'Media & Journalism', 'Student-run campus reporting, editorial newsletters, and media coverage.', 'OSL'),
('Community Happiness Club', 'Social Impact', 'Community outreach, charity drives, social service, and youth volunteering.', 'OSL')
ON DUPLICATE KEY UPDATE category=VALUES(category), description=VALUES(description), source=VALUES(source);

-- 2. Insert Student Members (6 distinct members per club across all 20 clubs)
-- We insert 120 student accounts (6 for each of the 20 clubs)
INSERT IGNORE INTO users (name, email, roll_no, password_hash, role) VALUES
-- Club 1 (C2S2 DHWANI CLUB)
('Aarav Sharma', 'aarav.dhwani1@chitkara.edu.in', '2410990101', 'Student@123', 'STUDENT'),
('Diya Patel', 'diya.dhwani2@chitkara.edu.in', '2410990102', 'Student@123', 'STUDENT'),
('Kabir Singh', 'kabir.dhwani3@chitkara.edu.in', '2410990103', 'Student@123', 'STUDENT'),
('Ananya Gupta', 'ananya.dhwani4@chitkara.edu.in', '2410990104', 'Student@123', 'STUDENT'),
('Ishaan Verma', 'ishaan.dhwani5@chitkara.edu.in', '2410990105', 'Student@123', 'STUDENT'),
('Rhea Sen', 'rhea.dhwani6@chitkara.edu.in', '2410990106', 'Student@123', 'STUDENT'),

-- Club 2 (C2S2 THE BHANGRA REGIMENT CLUB)
('Harpreet Singh', 'harpreet.tbr1@chitkara.edu.in', '2410990201', 'Student@123', 'STUDENT'),
('Simran Kaur', 'simran.tbr2@chitkara.edu.in', '2410990202', 'Student@123', 'STUDENT'),
('Gurpreet Gill', 'gurpreet.tbr3@chitkara.edu.in', '2410990203', 'Student@123', 'STUDENT'),
('Jasleen Sandhu', 'jasleen.tbr4@chitkara.edu.in', '2410990204', 'Student@123', 'STUDENT'),
('Navjot Dhillon', 'navjot.tbr5@chitkara.edu.in', '2410990205', 'Student@123', 'STUDENT'),
('Amanat Sidhu', 'amanat.tbr6@chitkara.edu.in', '2410990206', 'Student@123', 'STUDENT'),

-- Club 3 (C2S2 CUSTODY CLUB)
('Rohan Mehta', 'rohan.custody1@chitkara.edu.in', '2410990301', 'Student@123', 'STUDENT'),
('Kritika Roy', 'kritika.custody2@chitkara.edu.in', '2410990302', 'Student@123', 'STUDENT'),
('Aditya Joshi', 'aditya.custody3@chitkara.edu.in', '2410990303', 'Student@123', 'STUDENT'),
('Tanya Chawla', 'tanya.custody4@chitkara.edu.in', '2410990304', 'Student@123', 'STUDENT'),
('Sahil Sethi', 'sahil.custody5@chitkara.edu.in', '2410990305', 'Student@123', 'STUDENT'),
('Neha Bhatia', 'neha.custody6@chitkara.edu.in', '2410990306', 'Student@123', 'STUDENT'),

-- Club 4 (C2S2 NATRAJ CLUB)
('Meera Iyer', 'meera.natraj1@chitkara.edu.in', '2410990401', 'Student@123', 'STUDENT'),
('Radhika Nambiar', 'radhika.natraj2@chitkara.edu.in', '2410990402', 'Student@123', 'STUDENT'),
('Anjali Menon', 'anjali.natraj3@chitkara.edu.in', '2410990403', 'Student@123', 'STUDENT'),
('Pooja Pillai', 'pooja.natraj4@chitkara.edu.in', '2410990404', 'Student@123', 'STUDENT'),
('Shruti Nair', 'shruti.natraj5@chitkara.edu.in', '2410990405', 'Student@123', 'STUDENT'),
('Divya Rao', 'divya.natraj6@chitkara.edu.in', '2410990406', 'Student@123', 'STUDENT'),

-- Club 5 (C2S2 NATSAMRAT CLUB)
('Devansh Saxena', 'devansh.natsamrat1@chitkara.edu.in', '2410990501', 'Student@123', 'STUDENT'),
('Priya Pandey', 'priya.natsamrat2@chitkara.edu.in', '2410990502', 'Student@123', 'STUDENT'),
('Ayush Tiwari', 'ayush.natsamrat3@chitkara.edu.in', '2410990503', 'Student@123', 'STUDENT'),
('Shreya Mishra', 'shreya.natsamrat4@chitkara.edu.in', '2410990504', 'Student@123', 'STUDENT'),
('Gaurav Shukla', 'gaurav.natsamrat5@chitkara.edu.in', '2410990505', 'Student@123', 'STUDENT'),
('Ritu Dubey', 'ritu.natsamrat6@chitkara.edu.in', '2410990506', 'Student@123', 'STUDENT'),

-- Club 6 (C2S2 PANACHE CLUB)
('Armaan Malik', 'armaan.panache1@chitkara.edu.in', '2410990601', 'Student@123', 'STUDENT'),
('Sanya Mirza', 'sanya.panache2@chitkara.edu.in', '2410990602', 'Student@123', 'STUDENT'),
('Varun Bahl', 'varun.panache3@chitkara.edu.in', '2410990603', 'Student@123', 'STUDENT'),
('Natasha Paul', 'natasha.panache4@chitkara.edu.in', '2410990604', 'Student@123', 'STUDENT'),
('Karan Singhania', 'karan.panache5@chitkara.edu.in', '2410990605', 'Student@123', 'STUDENT'),
('Tara Deshmukh', 'tara.panache6@chitkara.edu.in', '2410990606', 'Student@123', 'STUDENT'),

-- Club 7 (C2S2 REFLECTION CLUB)
('Chirag Jain', 'chirag.reflect1@chitkara.edu.in', '2410990701', 'Student@123', 'STUDENT'),
('Bhavna Kothari', 'bhavna.reflect2@chitkara.edu.in', '2410990702', 'Student@123', 'STUDENT'),
('Hardik Shah', 'hardik.reflect3@chitkara.edu.in', '2410990703', 'Student@123', 'STUDENT'),
('Kinjal Doshi', 'kinjal.reflect4@chitkara.edu.in', '2410990704', 'Student@123', 'STUDENT'),
('Mihir Parekh', 'mihir.reflect5@chitkara.edu.in', '2410990705', 'Student@123', 'STUDENT'),
('Palak Vora', 'palak.reflect6@chitkara.edu.in', '2410990706', 'Student@123', 'STUDENT'),

-- Club 8 (ALGOSORT CLUB)
('Arjun Mittal', 'arjun.algo1@chitkara.edu.in', '2410990801', 'Student@123', 'STUDENT'),
('Deepak Bansal', 'deepak.algo2@chitkara.edu.in', '2410990802', 'Student@123', 'STUDENT'),
('Gargi Aggarwal', 'gargi.algo3@chitkara.edu.in', '2410990803', 'Student@123', 'STUDENT'),
('Nikhil Goyal', 'nikhil.algo4@chitkara.edu.in', '2410990804', 'Student@123', 'STUDENT'),
('Pranav Singla', 'pranav.algo5@chitkara.edu.in', '2410990805', 'Student@123', 'STUDENT'),
('Sonal Garg', 'sonal.algo6@chitkara.edu.in', '2410990806', 'Student@123', 'STUDENT'),

-- Club 9 (AKSHAR CLUB)
('Akash Sengupta', 'akash.akshar1@chitkara.edu.in', '2410990901', 'Student@123', 'STUDENT'),
('Debolina Bose', 'debolina.akshar2@chitkara.edu.in', '2410990902', 'Student@123', 'STUDENT'),
('Sourav Das', 'sourav.akshar3@chitkara.edu.in', '2410990903', 'Student@123', 'STUDENT'),
('Trisha Roy', 'trisha.akshar4@chitkara.edu.in', '2410990904', 'Student@123', 'STUDENT'),
('Abhishek Dey', 'abhishek.akshar5@chitkara.edu.in', '2410990905', 'Student@123', 'STUDENT'),
('Oindrila Ghosh', 'oindrila.akshar6@chitkara.edu.in', '2410990906', 'Student@123', 'STUDENT'),

-- Club 10 (CAMRAY CLUB)
('Manish Kaushik', 'manish.camray1@chitkara.edu.in', '2410991001', 'Student@123', 'STUDENT'),
('Swati Bhardwaj', 'swati.camray2@chitkara.edu.in', '2410991002', 'Student@123', 'STUDENT'),
('Yatin Vashisht', 'yatin.camray3@chitkara.edu.in', '2410991003', 'Student@123', 'STUDENT'),
('Komal Sharma', 'komal.camray4@chitkara.edu.in', '2410991004', 'Student@123', 'STUDENT'),
('Lalit Dogra', 'lalit.camray5@chitkara.edu.in', '2410991005', 'Student@123', 'STUDENT'),
('Pooja Rana', 'pooja.camray6@chitkara.edu.in', '2410991006', 'Student@123', 'STUDENT'),

-- Club 11 (Code2Chill)
('Aditya Singhania', 'aditya.chill1@chitkara.edu.in', '2410991101', 'Student@123', 'STUDENT'),
('Bhavya Jindal', 'bhavya.chill2@chitkara.edu.in', '2410991102', 'Student@123', 'STUDENT'),
('Chaitanya Sood', 'chaitanya.chill3@chitkara.edu.in', '2410991103', 'Student@123', 'STUDENT'),
('Darpan Rana', 'darpan.chill4@chitkara.edu.in', '2410991104', 'Student@123', 'STUDENT'),
('Ekta Mahajan', 'ekta.chill5@chitkara.edu.in', '2410991105', 'Student@123', 'STUDENT'),
('Farhan Akhtar', 'farhan.chill6@chitkara.edu.in', '2410991106', 'Student@123', 'STUDENT'),

-- Club 12 (Nexera A.I)
('Gautam Gambhir', 'gautam.ai1@chitkara.edu.in', '2410991201', 'Student@123', 'STUDENT'),
('Himani Arora', 'himani.ai2@chitkara.edu.in', '2410991202', 'Student@123', 'STUDENT'),
('Inderjeet Bhatti', 'inderjeet.ai3@chitkara.edu.in', '2410991203', 'Student@123', 'STUDENT'),
('Juhi Chawla', 'juhi.ai4@chitkara.edu.in', '2410991204', 'Student@123', 'STUDENT'),
('Kartik Aaryan', 'kartik.ai5@chitkara.edu.in', '2410991205', 'Student@123', 'STUDENT'),
('Lavanya Rao', 'lavanya.ai6@chitkara.edu.in', '2410991206', 'Student@123', 'STUDENT'),

-- Club 13 (Chitkara MUN Society)
('Madhav Khemka', 'madhav.mun1@chitkara.edu.in', '2410991301', 'Student@123', 'STUDENT'),
('Nandini Murthy', 'nandini.mun2@chitkara.edu.in', '2410991302', 'Student@123', 'STUDENT'),
('Omkar Salvi', 'omkar.mun3@chitkara.edu.in', '2410991303', 'Student@123', 'STUDENT'),
('Parineeti Dixit', 'parineeti.mun4@chitkara.edu.in', '2410991304', 'Student@123', 'STUDENT'),
('Qasim Ali', 'qasim.mun5@chitkara.edu.in', '2410991305', 'Student@123', 'STUDENT'),
('Rhea Chakraborty', 'rhea.mun6@chitkara.edu.in', '2410991306', 'Student@123', 'STUDENT'),

-- Club 14 (Chitkara Research Club)
('Samarth Goel', 'samarth.res1@chitkara.edu.in', '2410991401', 'Student@123', 'STUDENT'),
('Twinkle Khanna', 'twinkle.res2@chitkara.edu.in', '2410991402', 'Student@123', 'STUDENT'),
('Utkarsh Dwivedi', 'utkarsh.res3@chitkara.edu.in', '2410991403', 'Student@123', 'STUDENT'),
('Vaani Kapoor', 'vaani.res4@chitkara.edu.in', '2410991404', 'Student@123', 'STUDENT'),
('Waseem Jaffer', 'waseem.res5@chitkara.edu.in', '2410991405', 'Student@123', 'STUDENT'),
('Yamini Reddy', 'yamini.res6@chitkara.edu.in', '2410991406', 'Student@123', 'STUDENT'),

-- Club 15 (DGIT SQUAD)
('Zain Imam', 'zain.dgit1@chitkara.edu.in', '2410991501', 'Student@123', 'STUDENT'),
('Aayushmann Khurrana', 'aayush.dgit2@chitkara.edu.in', '2410991502', 'Student@123', 'STUDENT'),
('Bhumi Pednekar', 'bhumi.dgit3@chitkara.edu.in', '2410991503', 'Student@123', 'STUDENT'),
('Chetan Bhagat', 'chetan.dgit4@chitkara.edu.in', '2410991504', 'Student@123', 'STUDENT'),
('Disha Patani', 'disha.dgit5@chitkara.edu.in', '2410991505', 'Student@123', 'STUDENT'),
('Emraan Hashmi', 'emraan.dgit6@chitkara.edu.in', '2410991506', 'Student@123', 'STUDENT'),

-- Club 16 (Athletica Club)
('Fatima Sana', 'fatima.ath1@chitkara.edu.in', '2410991601', 'Student@123', 'STUDENT'),
('Guru Randhawa', 'guru.ath2@chitkara.edu.in', '2410991602', 'Student@123', 'STUDENT'),
('Huma Qureshi', 'huma.ath3@chitkara.edu.in', '2410991603', 'Student@123', 'STUDENT'),
('Irfan Pathan', 'irfan.ath4@chitkara.edu.in', '2410991604', 'Student@123', 'STUDENT'),
('Jacqueline Fern', 'jacqueline.ath5@chitkara.edu.in', '2410991605', 'Student@123', 'STUDENT'),
('Kapil Dev', 'kapil.ath6@chitkara.edu.in', '2410991606', 'Student@123', 'STUDENT'),

-- Club 17 (Colour Canvas)
('Lata Mangeshkar', 'lata.canvas1@chitkara.edu.in', '2410991701', 'Student@123', 'STUDENT'),
('Mohit Chauhan', 'mohit.canvas2@chitkara.edu.in', '2410991702', 'Student@123', 'STUDENT'),
('Niti Taylor', 'niti.canvas3@chitkara.edu.in', '2410991703', 'Student@123', 'STUDENT'),
('Ojaswi Arora', 'ojaswi.canvas4@chitkara.edu.in', '2410991704', 'Student@123', 'STUDENT'),
('Pankaj Tripathi', 'pankaj.canvas5@chitkara.edu.in', '2410991705', 'Student@123', 'STUDENT'),
('Radhika Madan', 'radhika.canvas6@chitkara.edu.in', '2410991706', 'Student@123', 'STUDENT'),

-- Club 18 (Mind Clash)
('Sachin Tendulkar', 'sachin.mind1@chitkara.edu.in', '2410991801', 'Student@123', 'STUDENT'),
('Tapsee Pannu', 'tapsee.mind2@chitkara.edu.in', '2410991802', 'Student@123', 'STUDENT'),
('Udit Narayan', 'udit.mind3@chitkara.edu.in', '2410991803', 'Student@123', 'STUDENT'),
('Vidya Balan', 'vidya.mind4@chitkara.edu.in', '2410991804', 'Student@123', 'STUDENT'),
('Warina Hussain', 'warina.mind5@chitkara.edu.in', '2410991805', 'Student@123', 'STUDENT'),
('Yusuf Pathan', 'yusuf.mind6@chitkara.edu.in', '2410991806', 'Student@123', 'STUDENT'),

-- Club 19 (The Chitkara Press)
('Zareen Khan', 'zareen.press1@chitkara.edu.in', '2410991901', 'Student@123', 'STUDENT'),
('Ali Fazal', 'ali.press2@chitkara.edu.in', '2410991902', 'Student@123', 'STUDENT'),
('Boman Irani', 'boman.press3@chitkara.edu.in', '2410991903', 'Student@123', 'STUDENT'),
('Chitrangada Singh', 'chitra.press4@chitkara.edu.in', '2410991904', 'Student@123', 'STUDENT'),
('Dhanush Raja', 'dhanush.press5@chitkara.edu.in', '2410991905', 'Student@123', 'STUDENT'),
('Esha Gupta', 'esha.press6@chitkara.edu.in', '2410991906', 'Student@123', 'STUDENT'),

-- Club 20 (Community Happiness Club)
('Fardeen Khan', 'fardeen.happy1@chitkara.edu.in', '2410992001', 'Student@123', 'STUDENT'),
('Genelia DSouza', 'genelia.happy2@chitkara.edu.in', '2410992002', 'Student@123', 'STUDENT'),
('Harshvardhan Rane', 'harsh.happy3@chitkara.edu.in', '2410992003', 'Student@123', 'STUDENT'),
('Ileana DCruz', 'ileana.happy4@chitkara.edu.in', '2410992004', 'Student@123', 'STUDENT'),
('Jimmy Shergill', 'jimmy.happy5@chitkara.edu.in', '2410992005', 'Student@123', 'STUDENT'),
('Kalki Koechlin', 'kalki.happy6@chitkara.edu.in', '2410992006', 'Student@123', 'STUDENT');

-- 3. Link students to their respective clubs with APPROVED status (6 members per club)
INSERT IGNORE INTO club_members (user_id, club_id, status)
SELECT u.id, c.id, 'APPROVED'
FROM users u
JOIN clubs c ON (
    (c.name = 'C2S2 DHWANI CLUB' AND u.email LIKE '%.dhwani%@chitkara.edu.in') OR
    (c.name = 'C2S2 THE BHANGRA REGIMENT CLUB' AND u.email LIKE '%.tbr%@chitkara.edu.in') OR
    (c.name = 'C2S2 CUSTODY CLUB' AND u.email LIKE '%.custody%@chitkara.edu.in') OR
    (c.name = 'C2S2 NATRAJ CLUB' AND u.email LIKE '%.natraj%@chitkara.edu.in') OR
    (c.name = 'C2S2 NATSAMRAT CLUB' AND u.email LIKE '%.natsamrat%@chitkara.edu.in') OR
    (c.name = 'C2S2 PANACHE CLUB' AND u.email LIKE '%.panache%@chitkara.edu.in') OR
    (c.name = 'C2S2 REFLECTION CLUB' AND u.email LIKE '%.reflect%@chitkara.edu.in') OR
    (c.name = 'ALGOSORT CLUB' AND u.email LIKE '%.algo%@chitkara.edu.in') OR
    (c.name = 'AKSHAR CLUB' AND u.email LIKE '%.akshar%@chitkara.edu.in') OR
    (c.name = 'CAMRAY CLUB' AND u.email LIKE '%.camray%@chitkara.edu.in') OR
    (c.name = 'Code2Chill' AND u.email LIKE '%.chill%@chitkara.edu.in') OR
    (c.name = 'Nexera A.I' AND u.email LIKE '%.ai%@chitkara.edu.in') OR
    (c.name = 'Chitkara MUN Society' AND u.email LIKE '%.mun%@chitkara.edu.in') OR
    (c.name = 'Chitkara Research Club' AND u.email LIKE '%.res%@chitkara.edu.in') OR
    (c.name = 'DGIT SQUAD' AND u.email LIKE '%.dgit%@chitkara.edu.in') OR
    (c.name = 'Athletica Club' AND u.email LIKE '%.ath%@chitkara.edu.in') OR
    (c.name = 'Colour Canvas' AND u.email LIKE '%.canvas%@chitkara.edu.in') OR
    (c.name = 'Mind Clash' AND u.email LIKE '%.mind%@chitkara.edu.in') OR
    (c.name = 'The Chitkara Press' AND u.email LIKE '%.press%@chitkara.edu.in') OR
    (c.name = 'Community Happiness Club' AND u.email LIKE '%.happy%@chitkara.edu.in')
);

-- 4. Insert Campus Events
INSERT INTO events (club_id, title, category, event_date, event_time, venue, capacity, description, status) VALUES 
((SELECT id FROM clubs WHERE name='C2S2 DHWANI CLUB' LIMIT 1), 'Vocal Workshop & Jam Session', 'WORKSHOP', '2026-11-26', '09:00 AM', 'Rhapsody Hall, Sportorium First floor', 80, 'Learn vocal techniques, pitch control, and rhythm with faculty mentors.', 'OPEN'),
((SELECT id FROM clubs WHERE name='Code2Chill' LIMIT 1), 'HackCampus 24-Hour Hackathon', 'TECHNICAL', '2026-11-28', '10:00 AM', 'Turing Computing Lab, Block B', 120, 'Collegiate coding hackathon focusing on practical software problem solving.', 'OPEN'),
((SELECT id FROM clubs WHERE name='Nexera A.I' LIMIT 1), 'AI & Machine Learning Bootcamp', 'WORKSHOP', '2026-12-02', '02:00 PM', 'Einstein Hall, Galileo Block', 100, 'Hands-on practical training on modern AI models and Python/Java architectures.', 'OPEN'),
((SELECT id FROM clubs WHERE name='C2S2 THE BHANGRA REGIMENT CLUB' LIMIT 1), 'Annual Bhangra Boot Camp', 'CULTURAL', '2026-12-05', '04:00 PM', 'Sportorium Ground Floor', 90, 'Traditional Punjabi folk dance workshop and performance choreography.', 'OPEN'),
((SELECT id FROM clubs WHERE name='ALGOSORT CLUB' LIMIT 1), 'CodeWars: Competitive DSA Contest', 'TECHNICAL', '2026-12-08', '11:00 AM', 'Galileo Lab 3', 80, 'Speed algorithm competition testing problem solving and dynamic programming.', 'OPEN');
