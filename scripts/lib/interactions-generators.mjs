import { faker } from "@faker-js/faker";
import bcrypt from "bcryptjs";

faker.seed(42);

export function hashPassword(plainText) {
  return bcrypt.hashSync(plainText, 12);
}

export const ADMIN_PASSWORD = "admin123";
export const PATRON_PASSWORD = "Password123!";

export function generateUsers(count = 10) {
  const adminHash = hashPassword(ADMIN_PASSWORD);
  const patronHash = hashPassword(PATRON_PASSWORD);

  const users = [
    {
      username: "App Admin",
      email: "admin@example.com",
      password: adminHash,
      role: "ADMIN",
      type: "ADMIN",
    },
    {
      username: "Alex Morgan",
      email: "alex@demo.com",
      password: patronHash,
      role: "USER",
      type: "PRIMARY_PATRON",
    },
    {
      username: "Sarah Jenkins",
      email: "sarah@demo.com",
      password: patronHash,
      role: "USER",
      type: "OVERDUE_PATRON",
    },
  ];

  for (let i = 0; i < count; i++) {
    const firstName = faker.person.firstName();
    const lastName = faker.person.lastName();
    users.push({
      username: `${firstName} ${lastName}`,
      email: faker.internet.email({ firstName, lastName }).toLowerCase(),
      password: patronHash,
      role: "USER",
      type: "BACKGROUND_PATRON",
    });
  }

  return users;
}

export function generateNaturalReview(bookTitle, rating) {
  const shortTitle = bookTitle.length > 30 ? bookTitle.slice(0, 27) + "..." : bookTitle;
  let text;

  if (rating >= 4) {
    const openings = [
      `An exceptional read on ${shortTitle}.`,
      `Really enjoyed reading ${shortTitle}.`,
      `A thoroughly comprehensive book.`,
      `Highly recommended for software engineers.`,
    ];
    const details = [
      `The concepts are explained clearly and the practical examples make modern practices easy to follow.`,
      `The author provides deep insights that are directly applicable to production systems.`,
      `Clear explanations, well-structured chapters, and practical takeaways throughout.`,
    ];
    const closings = [
      `Essential reading for anyone looking to build high-quality software.`,
      `Deserves a spot on every developer's bookshelf.`,
      `Looking forward to revisiting several chapters soon.`,
    ];
    text = `${faker.helpers.arrayElement(openings)} ${faker.helpers.arrayElement(details)} ${faker.helpers.arrayElement(closings)}`;
  } else if (rating === 3) {
    const openings = [
      `Solid overview in ${shortTitle}.`,
      `A decent introduction with good foundational material.`,
      `Covers the core fundamentals well.`,
    ];
    const details = [
      `Some chapters feel slightly dated, but the fundamental concepts still hold up.`,
      `Good for newcomers, though experienced developers might want more advanced examples.`,
      `Clear diagrams and code samples, but pacing slows down in the middle chapters.`,
    ];
    text = `${faker.helpers.arrayElement(openings)} ${faker.helpers.arrayElement(details)}`;
  } else {
    const openings = [
      `Found ${shortTitle} somewhat difficult to follow.`,
      `A bit repetitive and dry in its delivery.`,
    ];
    const details = [
      `Could use more real-world examples rather than high-level theoretical overviews.`,
      `The explanations felt rushed and the code samples required extra research.`,
    ];
    text = `${faker.helpers.arrayElement(openings)} ${faker.helpers.arrayElement(details)}`;
  }

  if (text.length > 250) {
    text = text.slice(0, 247).trim() + "...";
  }
  return text;
}

export function generateReviews(users, books) {
  const reviews = [];
  const patrons = users.filter((u) => u.role === "USER");
  const seen = new Set();

  for (const book of books) {
    const count = 1 + faker.number.int({ min: 1, max: 3 });
    const pool = faker.helpers.shuffle([...patrons]).slice(0, count);

    for (const patron of pool) {
      const pairKey = `${patron.email}:::${book.title}`;
      if (seen.has(pairKey)) continue;
      seen.add(pairKey);

      const rating = faker.helpers.weightedArrayElement([
        { weight: 5, value: 5.0 },
        { weight: 4, value: 4.5 },
        { weight: 3, value: 4.0 },
        { weight: 2, value: 3.5 },
        { weight: 1, value: 3.0 },
      ]);

      reviews.push({
        userEmail: patron.email,
        bookTitle: book.title,
        rating,
        reviewDescription: generateNaturalReview(book.title, rating),
      });
    }
  }

  return reviews;
}

export function generateMessages(users) {
  const patrons = users.filter((u) => u.role === "USER");
  const templates = [
    {
      title: "Extending borrowing period for technical books",
      question: "Hello, could we get an extra week on technical reference books during exam preparation periods?",
      response: "Hello! We have added an automatic 7-day renewal option directly from your shelf for all active loans.",
      closed: true,
    },
    {
      title: "Book recommendation: Kubernetes in Action",
      question: "Could the library consider stocking Kubernetes in Action 2nd Edition?",
      response: "Thanks for the suggestion! We have ordered digital copies and they will appear in the catalog shortly.",
      closed: true,
    },
    {
      title: "Late fee inquiry",
      question: "I returned my overdue book yesterday. How long before the system clears my account hold?",
      response: "Payments are processed instantly through Stripe, and account status unlocks automatically.",
      closed: true,
    },
    {
      title: "Internal PDF reader bookmark feature",
      question: "Does the PDF reader automatically remember where I left off across devices?",
      response: "Yes! Your reading progress is synchronized with your patron profile across all sessions.",
      closed: true,
    },
    {
      title: "Search filter suggestions",
      question: "Would it be possible to filter books by available copies only?",
      response: null,
      closed: false,
    },
    {
      title: "Offline download request",
      question: "Are internal books available for offline reading via mobile devices?",
      response: null,
      closed: false,
    },
  ];

  const messages = [];
  templates.forEach((t, idx) => {
    const patron = patrons[idx % patrons.length];
    messages.push({
      userEmail: patron.email,
      title: t.title,
      question: t.question,
      response: t.response,
      closed: t.closed,
    });
  });

  return messages;
}

